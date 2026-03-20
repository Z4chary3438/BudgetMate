package com.budgetmate.app.viewmodels;

import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.budgetmate.app.models.GoalDeposit;
import com.budgetmate.app.models.SavingGoal;
import com.budgetmate.app.models.Transaction;
import com.budgetmate.app.repositories.GoalDepositRepository;
import com.budgetmate.app.repositories.SavingGoalRepository;
import com.budgetmate.app.repositories.TransactionRepository;
import com.budgetmate.app.utils.BadgeManager;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SavingGoalViewModel extends AndroidViewModel {

    private final SavingGoalRepository  goalRepo;
    private final GoalDepositRepository depositRepo;
    private final TransactionRepository transactionRepo;
    private final ExecutorService       executor = Executors.newSingleThreadExecutor();

    // Fires when a goal is just completed — carries the goal name
    private final MutableLiveData<String> goalCompletedEvent = new MutableLiveData<>();
    // Fires when a new badge is earned — carries the badge index
    private final MutableLiveData<Integer> newBadgeEvent = new MutableLiveData<>();

    public SavingGoalViewModel(Application application) {
        super(application);
        goalRepo        = new SavingGoalRepository();
        depositRepo     = new GoalDepositRepository();
        transactionRepo = new TransactionRepository();
    }

    public LiveData<String>  getGoalCompletedEvent() { return goalCompletedEvent; }
    public LiveData<Integer> getNewBadgeEvent()       { return newBadgeEvent; }

    public void insert(SavingGoal goal) { goalRepo.insert(goal); }
    public void update(SavingGoal goal) { goalRepo.update(goal); }

    public LiveData<List<SavingGoal>> getAllGoals()       { return goalRepo.getAllGoals(); }
    public LiveData<List<SavingGoal>> getRecentGoals()    { return goalRepo.getRecentGoals(); }
    public LiveData<List<SavingGoal>> getCompletedGoals() { return goalRepo.getCompletedGoals(); }

    public void insertDeposit(GoalDeposit deposit) { depositRepo.insert(deposit); }

    public LiveData<List<GoalDeposit>> getDepositsForGoal(int goalId) {
        return depositRepo.getDepositsForGoal(goalId);
    }

    /** Marks a goal as completed, checks for new badge, fires events. */
    public void completeGoal(SavingGoal goal) {
        executor.execute(() -> {
            goal.setCompleted(true);
            goal.setCompletedDate(System.currentTimeMillis());
            // Use updateSync so the row is written BEFORE we count — no race condition
            goalRepo.updateSync(goal);

            // Only goals with target ₱500+ AND completed on or before deadline count toward badges
            boolean qualifies = goal.getTargetAmount() >= 1000
                    && goal.getCompletedDate() <= goal.getDeadline();
            if (qualifies) {
                // Count completed qualifying goals
                int count = goalRepo.getCompletedCountQualifyingSync();

                // Check if new badge earned
                BadgeManager bm = new BadgeManager(getApplication());
                int newBadge = bm.checkAndAwardBadge(count);
                if (newBadge >= 0) {
                    newBadgeEvent.postValue(newBadge);
                }
            }

            // Always fire the goal-completed celebration
            goalCompletedEvent.postValue(goal.getName());
        });
    }

    public void deleteGoalWithRefundChoice(SavingGoal goal, boolean refund) {
        executor.execute(() -> {
            if (refund) {
                transactionRepo.deleteGoalExpenses(goal.getName());
            }
            depositRepo.deleteAllForGoal(goal.getId());
            goalRepo.deleteSync(goal);
        });
    }

    public void addAmountToGoal(SavingGoal goal, double amount, String source) {
        goal.setSavedAmount(goal.getSavedAmount() + amount);
        goalRepo.update(goal);
        depositRepo.insert(new GoalDeposit(goal.getId(), amount, source, System.currentTimeMillis()));
        transactionRepo.insert(new Transaction(
                goal.getName() + " (" + source + ")",
                amount, "expense", "Saving Goal",
                System.currentTimeMillis(),
                "Goal deposit from " + source
        ));
    }

    /** Withdraw: subtracts from saved, reverses the matching deposit expense. Income is never touched. */
    public boolean withdrawFromGoal(SavingGoal goal, double amount) {
        if (amount > goal.getSavedAmount()) return false;
        goal.setSavedAmount(goal.getSavedAmount() - amount);
        goalRepo.update(goal);
        // Record withdrawal in deposit history
        depositRepo.insert(new GoalDeposit(goal.getId(), -amount, "Withdrawal", System.currentTimeMillis()));
        // Delete the most recent matching expense — reverses the deposit, income untouched
        transactionRepo.deleteLatestMatchingExpense(goal.getName(), amount);
        return true;
    }

    /** Edit: update name, target, deadline, and source. */
    public void editGoal(SavingGoal goal, String name, double target, long deadline, String source) {
        goal.setName(name);
        goal.setTargetAmount(target);
        goal.setDeadline(deadline);
        goal.setSource(source);
        goalRepo.update(goal);
    }
}