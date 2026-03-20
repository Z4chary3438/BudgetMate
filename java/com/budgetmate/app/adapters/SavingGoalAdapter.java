package com.budgetmate.app.adapters;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.RecyclerView;
import com.budgetmate.app.R;
import com.budgetmate.app.databinding.ItemSavingGoalBinding;
import com.budgetmate.app.models.GoalDeposit;
import com.budgetmate.app.models.SavingGoal;
import com.budgetmate.app.utils.CurrencyFormatter;
import com.budgetmate.app.utils.PinManager;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SavingGoalAdapter extends RecyclerView.Adapter<SavingGoalAdapter.ViewHolder> {

    public interface OnDeleteClickListener   { void onDelete(SavingGoal goal, boolean refund); }
    public interface OnAddAmountListener     { void onAddAmount(SavingGoal goal, double amount, String source); }
    public interface OnGetDepositsListener   { LiveData<List<GoalDeposit>> getDeposits(int goalId); }
    public interface OnCompleteGoalListener  { void onComplete(SavingGoal goal); }
    public interface OnEditClickListener     { void onEdit(SavingGoal goal); }
    public interface OnWithdrawListener      { void onWithdraw(SavingGoal goal, double amount); }

    private List<SavingGoal> goals = new ArrayList<>();
    private double currentBalance = 0;
    private final java.util.HashSet<String> expandedGoalIds = new java.util.HashSet<>();

    public void setBalance(double balance) {
        this.currentBalance = balance;
    }

    private final OnDeleteClickListener  deleteListener;
    private final OnAddAmountListener    addAmountListener;
    private final OnGetDepositsListener  depositsListener;
    private final OnCompleteGoalListener completeListener;
    private final OnEditClickListener    editListener;
    private final OnWithdrawListener     withdrawListener;
    private final LifecycleOwner         lifecycleOwner;

    public SavingGoalAdapter(OnDeleteClickListener d, OnAddAmountListener a,
                             OnGetDepositsListener dep, OnCompleteGoalListener c,
                             OnEditClickListener e, LifecycleOwner lo) {
        this.deleteListener    = d;
        this.addAmountListener = a;
        this.depositsListener  = dep;
        this.completeListener  = c;
        this.editListener      = e;
        this.withdrawListener  = null;
        this.lifecycleOwner    = lo;
    }

    public SavingGoalAdapter(OnDeleteClickListener d, OnAddAmountListener a,
                             OnGetDepositsListener dep, OnCompleteGoalListener c,
                             OnEditClickListener e, OnWithdrawListener w, LifecycleOwner lo) {
        this.deleteListener    = d;
        this.addAmountListener = a;
        this.depositsListener  = dep;
        this.completeListener  = c;
        this.editListener      = e;
        this.withdrawListener  = w;
        this.lifecycleOwner    = lo;
    }

    public void setGoals(List<SavingGoal> newGoals) {
        if (newGoals == null) newGoals = new ArrayList<>();
        this.goals = new ArrayList<>(newGoals);
        notifyDataSetChanged();
    }

    @NonNull @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemSavingGoalBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull ViewHolder holder, int position) { holder.bind(goals.get(position)); }
    @Override public int getItemCount() { return goals.size(); }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemSavingGoalBinding b;
        private String  selectedSource = "Wallet";
        private boolean historyVisible = false;

        ViewHolder(ItemSavingGoalBinding b) { super(b.getRoot()); this.b = b; }

        void bind(SavingGoal goal) {
            selectedSource = goal.getSource() != null ? goal.getSource() : "Wallet";
            historyVisible = false;
            b.historyContainer.setVisibility(View.GONE);
            b.tvToggleHistory.setText("Show ▾");

            // Restore expand state from set
            boolean expanded = expandedGoalIds.contains(goal.getFirestoreId());
            b.layoutExpandable.setVisibility(expanded ? View.VISIBLE : View.GONE);

            // Card tap toggles expand/collapse with slide animation
            b.cardGoal.setOnClickListener(v -> {
                String id = goal.getFirestoreId();
                if (expandedGoalIds.contains(id)) {
                    expandedGoalIds.remove(id);
                    collapse(b.layoutExpandable);
                } else {
                    expandedGoalIds.add(id);
                    expand(b.layoutExpandable);
                }
            });

            // Source pill — show Wallet or Bank indicator
            boolean isBank = "Bank".equals(selectedSource);
            b.tvSourceLabel.setText(selectedSource);
            b.ivSourceIcon.setImageResource(isBank ? R.drawable.ic_bank : R.drawable.ic_wallet);

            // Hidden source buttons stay gone (layout keeps the IDs so binding compiles)
            b.btnSourceWallet.setVisibility(View.GONE);
            b.btnSourceBank.setVisibility(View.GONE);

            b.tvGoalName.setText(goal.getName());
            b.tvSavedAmount.setText(CurrencyFormatter.format(goal.getSavedAmount()));
            b.tvTargetAmount.setText(CurrencyFormatter.format(goal.getTargetAmount()));
            b.tvPercent.setText(goal.getProgressPercent() + "%");
            b.progressBar.setProgress(goal.getProgressPercent());

            String deadline = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                    .format(new Date(goal.getDeadline()));
            b.tvDeadline.setText(deadline);

            // Past deadline indicator
            boolean isPastDeadline = goal.getDeadline() < System.currentTimeMillis();
            b.tvPastDeadline.setVisibility(isPastDeadline ? View.VISIBLE : View.GONE);

            b.tvRemaining.setText("Remaining: " + CurrencyFormatter.format(goal.getRemainingAmount()));

            // Edit button
            if (editListener != null) {
                b.btnEdit.setOnClickListener(v -> editListener.onEdit(goal));
            }

            int color;
            if      (goal.getProgressPercent() >= 100) color = Color.parseColor("#00E5A0");
            else if (goal.getProgressPercent() >= 60)  color = Color.parseColor("#FFC14E");
            else                                        color = Color.parseColor("#7C6CF8");
            b.progressBar.setProgressTintList(ColorStateList.valueOf(color));

            b.tvToggleHistory.setOnClickListener(v -> {
                historyVisible = !historyVisible;
                b.historyContainer.setVisibility(historyVisible ? View.VISIBLE : View.GONE);
                b.tvToggleHistory.setText(historyVisible ? "Hide ▴" : "Show ▾");
            });

            if (depositsListener != null) {
                depositsListener.getDeposits(goal.getId()).observe(lifecycleOwner, this::renderDeposits);
            }

            // Source is locked — buttons are hidden, no click listeners needed

            // Complete button
            b.btnComplete.setOnClickListener(v -> {
                android.content.Context ctx = b.getRoot().getContext();
                if (goal.getSavedAmount() < goal.getTargetAmount()) {
                    new AlertDialog.Builder(ctx)
                            .setTitle("Goal Not Fully Funded")
                            .setMessage("You've saved " + CurrencyFormatter.format(goal.getSavedAmount())
                                    + " of " + CurrencyFormatter.format(goal.getTargetAmount())
                                    + ".\n\nYou haven't fully funded this goal yet.")
                            .setPositiveButton("OK", null)
                            .show();
                    return;
                }
                new AlertDialog.Builder(ctx)
                        .setTitle("Complete Goal")
                        .setMessage("Mark \"" + goal.getName() + "\" as completed? This will move it to your achievements.")
                        .setPositiveButton("Complete Goal", (d, w) -> {
                            if (completeListener != null) completeListener.onComplete(goal);
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });

            // Delete button
            b.btnDelete.setOnClickListener(v -> {
                android.content.Context ctx = b.getRoot().getContext();
                double saved = goal.getSavedAmount();
                if (saved <= 0) {
                    new AlertDialog.Builder(ctx)
                            .setTitle("Delete Goal")
                            .setMessage("Delete \"" + goal.getName() + "\"? This cannot be undone.")
                            .setPositiveButton("Delete", (d, w) -> deleteListener.onDelete(goal, false))
                            .setNegativeButton("Cancel", null)
                            .show();
                } else {
                    new AlertDialog.Builder(ctx)
                            .setTitle("Delete Goal")
                            .setMessage("\"" + goal.getName() + "\" has "
                                    + CurrencyFormatter.format(saved) + " saved.\n\nRefund this amount back to your balance?")
                            .setPositiveButton("Refund & Delete", (d, w) -> deleteListener.onDelete(goal, true))
                            .setNeutralButton("Delete Only",      (d, w) -> deleteListener.onDelete(goal, false))
                            .setNegativeButton("Cancel", null)
                            .show();
                }
            });

            // Add amount
            b.btnAdd.setOnClickListener(v -> {
                String amountStr = b.etAmount.getText().toString().trim();
                if (amountStr.isEmpty()) {
                    Toast.makeText(b.getRoot().getContext(), "Please enter an amount", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    double amount = Double.parseDouble(amountStr);
                    if (amount <= 0) {
                        Toast.makeText(b.getRoot().getContext(), "Amount must be > 0", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (currentBalance <= 0) {
                        Toast.makeText(b.getRoot().getContext(),
                                "Insufficient balance! You have no funds to add.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (amount > currentBalance) {
                        Toast.makeText(b.getRoot().getContext(),
                                "Insufficient balance! You only have "
                                        + CurrencyFormatter.format(currentBalance) + " available.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    double remaining = goal.getTargetAmount() - goal.getSavedAmount();
                    if (amount > remaining) {
                        Toast.makeText(b.getRoot().getContext(),
                                "Cannot exceed target! You can only add up to "
                                        + CurrencyFormatter.format(remaining) + ".",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (addAmountListener != null) addAmountListener.onAddAmount(goal, amount, selectedSource);
                    b.etAmount.setText("");
                    b.etAmount.clearFocus();
                    if (!historyVisible) {
                        historyVisible = true;
                        b.historyContainer.setVisibility(View.VISIBLE);
                        b.tvToggleHistory.setText("Hide ▴");
                    }
                    Toast.makeText(b.getRoot().getContext(),
                            CurrencyFormatter.format(amount) + " added from " + selectedSource, Toast.LENGTH_SHORT).show();
                } catch (NumberFormatException e) {
                    Toast.makeText(b.getRoot().getContext(), "Invalid amount", Toast.LENGTH_SHORT).show();
                }
            });

            // Withdraw button
            b.btnWithdraw.setOnClickListener(v -> {
                String amountStr = b.etAmount.getText().toString().trim();
                if (amountStr.isEmpty()) {
                    Toast.makeText(b.getRoot().getContext(), "Please enter an amount", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    double amount = Double.parseDouble(amountStr);
                    if (amount <= 0) {
                        Toast.makeText(b.getRoot().getContext(), "Amount must be > 0", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (amount > goal.getSavedAmount()) {
                        Toast.makeText(b.getRoot().getContext(),
                                "Cannot withdraw more than saved amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (withdrawListener != null) withdrawListener.onWithdraw(goal, amount);
                    b.etAmount.setText("");
                    b.etAmount.clearFocus();
                    Toast.makeText(b.getRoot().getContext(),
                            CurrencyFormatter.format(amount) + " withdrawn", Toast.LENGTH_SHORT).show();
                } catch (NumberFormatException e) {
                    Toast.makeText(b.getRoot().getContext(), "Invalid amount", Toast.LENGTH_SHORT).show();
                }
            });
        }

        private void renderDeposits(List<GoalDeposit> deposits) {
            b.depositList.removeAllViews();
            if (deposits == null || deposits.isEmpty()) {
                b.tvNoDeposits.setVisibility(View.VISIBLE);
                return;
            }
            b.tvNoDeposits.setVisibility(View.GONE);
            SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy  hh:mm a", Locale.getDefault());

            for (GoalDeposit deposit : deposits) {
                LinearLayout row = new LinearLayout(b.getRoot().getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rowParams.setMargins(0, 0, 0, dp(6));
                row.setLayoutParams(rowParams);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);

                boolean isWithdrawal = "Withdrawal".equals(deposit.getSource());

                // No source icon needed — wallet/bank label removed per design

                TextView tvDate = new TextView(b.getRoot().getContext());
                tvDate.setText(sdf.format(new Date(deposit.getDate())));
                tvDate.setTextColor(Color.parseColor("#6B7A99"));
                tvDate.setTextSize(10);
                tvDate.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                TextView tvAmount = new TextView(b.getRoot().getContext());
                String formattedAmount = CurrencyFormatter.format(Math.abs(deposit.getAmount())).replace("₱ ", "₱");
                tvAmount.setText((isWithdrawal ? "-" : "+") + formattedAmount);
                tvAmount.setTextColor(Color.parseColor(isWithdrawal ? "#FF6B6B" : "#00E5A0"));
                tvAmount.setTextSize(12);
                tvAmount.setTypeface(null, android.graphics.Typeface.BOLD);
                tvAmount.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

                row.addView(tvDate);
                row.addView(tvAmount);
                b.depositList.addView(row);
            }
        }

        private int dp(int dp) {
            return Math.round(dp * b.getRoot().getContext().getResources().getDisplayMetrics().density);
        }

        private void setSourceUI(String source) {
            boolean dark = new PinManager(b.getRoot().getContext()).isDarkMode();
            int whiteText = Color.parseColor("#FFFFFF");
            int mutedText = Color.parseColor(dark ? "#6B7A99" : "#4A7A62");
            boolean isWallet = "Wallet".equals(source);
            b.btnSourceWallet.setBackgroundResource(isWallet ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);
            b.btnSourceBank.setBackgroundResource(!isWallet ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);
            b.tvWalletLabel.setTextColor(isWallet ? whiteText : mutedText);
            b.tvBankLabel.setTextColor(!isWallet ? whiteText : mutedText);
            if (b.btnSourceWallet.getChildCount() > 0 && b.btnSourceWallet.getChildAt(0) instanceof ImageView)
                ((ImageView) b.btnSourceWallet.getChildAt(0)).setColorFilter(isWallet ? whiteText : mutedText);
            if (b.btnSourceBank.getChildCount() > 0 && b.btnSourceBank.getChildAt(0) instanceof ImageView)
                ((ImageView) b.btnSourceBank.getChildAt(0)).setColorFilter(!isWallet ? whiteText : mutedText);
        }
    }

    private void expand(android.view.View view) {
        // Measure full height
        view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(((android.view.View) view.getParent()).getWidth(),
                        android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(0,
                        android.view.View.MeasureSpec.UNSPECIFIED)
        );
        final int targetHeight = view.getMeasuredHeight();

        view.getLayoutParams().height = 0;
        view.setVisibility(View.VISIBLE);
        view.setAlpha(0f);

        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofInt(0, targetHeight);
        animator.setDuration(300);
        animator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            view.getLayoutParams().height = (int) a.getAnimatedValue();
            view.requestLayout();
            view.setAlpha((float) a.getAnimatedFraction());
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                view.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                view.setAlpha(1f);
            }
        });
        animator.start();
    }

    private void collapse(android.view.View view) {
        final int initialHeight = view.getMeasuredHeight();

        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofInt(initialHeight, 0);
        animator.setDuration(250);
        animator.setInterpolator(new android.view.animation.AccelerateInterpolator());
        animator.addUpdateListener(a -> {
            view.getLayoutParams().height = (int) a.getAnimatedValue();
            view.requestLayout();
            view.setAlpha(1f - a.getAnimatedFraction());
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                view.setVisibility(View.GONE);
                view.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                view.setAlpha(1f);
            }
        });
        animator.start();
    }
}