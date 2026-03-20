package com.budgetmate.app.viewmodels;

import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import com.budgetmate.app.models.Budget;
import com.budgetmate.app.models.SavingGoal;
import com.budgetmate.app.models.Transaction;
import com.budgetmate.app.repositories.BudgetRepository;
import com.budgetmate.app.repositories.SavingGoalRepository;
import com.budgetmate.app.repositories.TransactionRepository;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class DashboardViewModel extends AndroidViewModel {

    private final TransactionRepository transactionRepo;
    private final SavingGoalRepository goalRepo;
    private final BudgetRepository budgetRepo;

    private final LiveData<Double> totalIncome;
    private final LiveData<Double> totalExpenses;
    private final LiveData<List<Transaction>> recentTransactions;
    private final LiveData<List<Transaction>> allTransactions;
    private final LiveData<List<SavingGoal>> recentGoals;
    private final MediatorLiveData<Double> totalBalance = new MediatorLiveData<>();

    // Budget alerts — auto-computed from budgets + transactions
    private final MediatorLiveData<List<Budget>> budgetAlerts = new MediatorLiveData<>();
    private List<Budget> latestBudgets = new ArrayList<>();
    private List<Transaction> latestTransactions = new ArrayList<>();

    public DashboardViewModel(Application application) {
        super(application);
        transactionRepo = new TransactionRepository();
        goalRepo        = new SavingGoalRepository();
        budgetRepo      = new BudgetRepository();

        totalIncome        = transactionRepo.getTotalIncome();
        totalExpenses      = transactionRepo.getTotalExpenses();
        recentTransactions = transactionRepo.getRecentTransactions();
        allTransactions    = transactionRepo.getAllTransactions();
        recentGoals        = goalRepo.getRecentGoals();

        totalBalance.addSource(totalIncome,   income   -> computeBalance());
        totalBalance.addSource(totalExpenses, expenses -> computeBalance());

        // Wire budget alert computation
        Calendar cal = Calendar.getInstance();
        int month = cal.get(Calendar.MONTH) + 1;
        int year  = cal.get(Calendar.YEAR);

        LiveData<List<Budget>> budgetsByMonth = budgetRepo.getBudgetsByMonth(month, year);

        budgetAlerts.addSource(budgetsByMonth, budgets -> {
            latestBudgets = budgets != null ? budgets : new ArrayList<>();
            computeBudgetAlerts();
        });

        budgetAlerts.addSource(allTransactions, transactions -> {
            latestTransactions = transactions != null ? transactions : new ArrayList<>();
            computeBudgetAlerts();
        });
    }

    private void computeBalance() {
        Double income   = totalIncome.getValue();
        Double expenses = totalExpenses.getValue();
        double i = income   != null ? income   : 0;
        double e = expenses != null ? expenses : 0;
        totalBalance.setValue(i - e);
    }

    /**
     * Recomputes which budgets are near/exceeded based on current transactions.
     * This runs any time budgets OR transactions change — so the dashboard
     * always reflects the latest state without needing a manual refresh.
     */
    private void computeBudgetAlerts() {
        if (latestBudgets.isEmpty()) {
            budgetAlerts.setValue(new ArrayList<>());
            return;
        }

        Calendar cal = Calendar.getInstance();
        int month = cal.get(Calendar.MONTH);
        int year  = cal.get(Calendar.YEAR);

        Calendar startCal = Calendar.getInstance();
        startCal.set(year, month, 1, 0, 0, 0);
        startCal.set(Calendar.MILLISECOND, 0);
        long monthStart = startCal.getTimeInMillis();

        Calendar endCal = Calendar.getInstance();
        endCal.set(year, month, endCal.getActualMaximum(Calendar.DAY_OF_MONTH), 23, 59, 59);
        long monthEnd = endCal.getTimeInMillis();

        List<Budget> alerts = new ArrayList<>();

        for (Budget budget : latestBudgets) {
            double spent = 0;
            for (Transaction t : latestTransactions) {
                if ("expense".equals(t.getType())
                        && t.getCategory().equals(budget.getCategory())
                        && t.getDate() >= monthStart
                        && t.getDate() <= monthEnd) {
                    spent += t.getAmount();
                }
            }
            budget.setSpentAmount(spent);

            // Include in alerts if near (80%+) or exceeded
            if (budget.getProgressPercent() >= 80 || budget.isExceeded()) {
                alerts.add(budget);
            }
        }

        budgetAlerts.setValue(alerts);
    }

    public LiveData<Double>             getTotalIncome()        { return totalIncome; }
    public LiveData<Double>             getTotalExpenses()      { return totalExpenses; }
    public LiveData<Double>             getTotalBalance()       { return totalBalance; }
    public LiveData<List<Transaction>>  getRecentTransactions() { return recentTransactions; }
    public LiveData<List<Transaction>>  getAllTransactions()    { return allTransactions; }
    public LiveData<List<SavingGoal>>   getRecentGoals()       { return recentGoals; }
    public LiveData<List<Budget>>       getBudgetAlerts()      { return budgetAlerts; }

    public void addTransaction(Transaction transaction) {
        transactionRepo.insert(transaction);
    }
}
