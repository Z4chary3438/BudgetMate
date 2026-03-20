package com.budgetmate.app.activities;

import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.budgetmate.app.R;
import com.budgetmate.app.databinding.FragmentAchievementsBinding;
import com.budgetmate.app.models.SavingGoal;
import com.budgetmate.app.utils.BadgeManager;
import com.budgetmate.app.utils.CurrencyFormatter;
import com.budgetmate.app.viewmodels.SavingGoalViewModel;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AchievementsFragment extends Fragment {

    private FragmentAchievementsBinding binding;
    private SavingGoalViewModel viewModel;
    private BadgeManager badgeManager;

    // Badge image views and status texts in order: bronze, silver, gold, master
    private ImageView[] badgeImages;
    private TextView[]  badgeStatuses;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAchievementsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel    = new ViewModelProvider(this).get(SavingGoalViewModel.class);
        badgeManager = new BadgeManager(requireContext());

        binding.btnBack.setOnClickListener(v -> requireActivity().onBackPressed());

        badgeImages   = new ImageView[] {binding.ivBronze, binding.ivSilver, binding.ivGold, binding.ivMaster};
        badgeStatuses = new TextView[]  {binding.tvBronzeStatus, binding.tvSilverStatus, binding.tvGoldStatus, binding.tvMasterStatus};

        renderBadges();

        viewModel.getCompletedGoals().observe(getViewLifecycleOwner(), goals -> {
            renderCompletedGoals(goals);
            // Only count goals with targetAmount >= 1000 AND completed before deadline
            int qualifyingCount = 0;
            if (goals != null) {
                for (com.budgetmate.app.models.SavingGoal g : goals) {
                    if (g.getTargetAmount() >= 1000 && g.getCompletedDate() <= g.getDeadline()) {
                        qualifyingCount++;
                    }
                }
            }
            // Re-evaluate which badges should be earned based on qualifying count
            badgeManager.reEvaluateBadges(qualifyingCount);
            renderBadges();
            renderProgressBar(qualifyingCount);
        });
    }

    private void renderBadges() {
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        for (int i = 0; i < 4; i++) {
            if (badgeManager.isBadgeEarned(i)) {
                // Full color
                badgeImages[i].setColorFilter(null);
                badgeImages[i].setAlpha(1f);
                long earnedDate = badgeManager.getBadgeEarnedDate(i);
                badgeStatuses[i].setText("Earned " + sdf.format(new Date(earnedDate)));
                badgeStatuses[i].setTextColor(0xFF00E5A0);
            } else {
                // Grayscale + dim
                ColorMatrix cm = new ColorMatrix();
                cm.setSaturation(0);
                badgeImages[i].setColorFilter(new ColorMatrixColorFilter(cm));
                badgeImages[i].setAlpha(0.35f);
                badgeStatuses[i].setText("Complete " + BadgeManager.BADGE_THRESHOLDS[i] + " goals to unlock");
                badgeStatuses[i].setTextColor(0xFF6B7A99);
            }
        }
    }

    private void renderProgressBar(int completedCount) {
        int nextThreshold = -1;
        int prevThreshold = 0;
        for (int t : BadgeManager.BADGE_THRESHOLDS) {
            if (completedCount < t) { nextThreshold = t; break; }
            prevThreshold = t;
        }

        if (nextThreshold == -1) {
            binding.tvNextBadgeLabel.setText("All badges earned! You're a Finance Master!");
            binding.progressNextBadge.setProgress(100);
            binding.tvNextBadgeProgress.setText(completedCount + " goals completed");
        } else {
            int range    = nextThreshold - prevThreshold;
            int progress = completedCount - prevThreshold;
            int percent  = (int) ((progress / (float) range) * 100);

            // Find the next badge name
            String nextName = "";
            for (int i = 0; i < BadgeManager.BADGE_THRESHOLDS.length; i++) {
                if (BadgeManager.BADGE_THRESHOLDS[i] == nextThreshold) {
                    nextName = BadgeManager.BADGE_NAMES[i];
                    break;
                }
            }
            binding.tvNextBadgeLabel.setText("Progress to " + nextName);
            binding.progressNextBadge.setProgress(percent);
            binding.tvNextBadgeProgress.setText(completedCount + " / " + nextThreshold + " goals completed");
        }
    }

    private void renderCompletedGoals(List<SavingGoal> goals) {
        binding.completedGoalsList.removeAllViews();

        if (goals == null || goals.isEmpty()) {
            binding.tvNoCompletedGoals.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvNoCompletedGoals.setVisibility(View.GONE);

        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());

        for (SavingGoal goal : goals) {
            View row = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_completed_goal, binding.completedGoalsList, false);

            ((TextView) row.findViewById(R.id.tvCompletedName)).setText(goal.getName());
            ((TextView) row.findViewById(R.id.tvCompletedAmount)).setText(
                    CurrencyFormatter.format(goal.getTargetAmount()));
            ((TextView) row.findViewById(R.id.tvCompletedDate)).setText(
                    "Completed " + sdf.format(new Date(goal.getCompletedDate())));

            binding.completedGoalsList.addView(row);
        }
    }

    @Override
    public void onDestroyView() { super.onDestroyView(); binding = null; }
}