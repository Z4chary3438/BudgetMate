package com.budgetmate.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.budgetmate.app.R;
import com.budgetmate.app.databinding.ItemTransactionBinding;
import com.budgetmate.app.models.Transaction;
import com.budgetmate.app.utils.CurrencyFormatter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.ViewHolder> {

    public interface OnTransactionClickListener { void onClick(Transaction txn); }

    private List<Transaction> transactions = new ArrayList<>();
    private OnTransactionClickListener clickListener;

    public TransactionAdapter() {}

    public void setOnClickListener(OnTransactionClickListener listener) {
        this.clickListener = listener;
    }

    public void setTransactions(List<Transaction> transactions) {
        this.transactions = transactions != null ? transactions : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemTransactionBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(transactions.get(position));
    }

    @Override
    public int getItemCount() { return transactions.size(); }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemTransactionBinding b;
        private boolean noteExpanded = false;

        ViewHolder(ItemTransactionBinding b) {
            super(b.getRoot());
            this.b = b;
        }

        void bind(Transaction txn) {
            noteExpanded = false;
            b.layoutNote.setVisibility(View.GONE);

            b.tvTitle.setText(txn.getTitle());
            b.tvCategory.setText(txn.getCategory());
            b.tvDate.setText(new SimpleDateFormat("MMM dd, yyyy  hh:mm a", Locale.getDefault())
                    .format(new Date(txn.getDate())));

            if ("income".equals(txn.getType())) {
                b.tvAmount.setText("+" + CurrencyFormatter.format(txn.getAmount()));
                b.tvAmount.setTextColor(0xFF00E5A0);
            } else {
                b.tvAmount.setText("-" + CurrencyFormatter.format(txn.getAmount()));
                b.tvAmount.setTextColor(0xFFFF6B6B);
            }

            // Set drawable icon — clear tint so drawable colors show through
            b.ivCategoryIcon.setImageResource(getCategoryDrawable(txn.getCategory(), txn.getType()));
            b.ivCategoryIcon.setColorFilter(null);

            // Note handling
            boolean hasNote = txn.getNote() != null && !txn.getNote().trim().isEmpty();
            if (hasNote) {
                b.tvNote.setText(txn.getNote().trim());
                b.tvNoteHint.setVisibility(View.VISIBLE);
            } else {
                b.tvNoteHint.setVisibility(View.GONE);
            }

            // Tap → open detail sheet
            b.getRoot().setOnClickListener(v -> {
                if (clickListener != null) clickListener.onClick(txn);
            });
        }

        private int getCategoryDrawable(String category, String type) {
            if (category == null) return R.drawable.ic_cat_other;
            switch (category) {
                case "Housing":         return R.drawable.ic_cat_housing;
                case "Food & Dining":   return R.drawable.ic_cat_food;
                case "Transportation":  return R.drawable.ic_cat_transport;
                case "Education":       return R.drawable.ic_cat_education;
                case "Health":          return R.drawable.ic_cat_health;
                case "Subscriptions":   return R.drawable.ic_cat_subscriptions;
                case "Utilities":       return R.drawable.ic_cat_utilities;
                case "Shopping":        return R.drawable.ic_cat_shopping;
                case "Salary":          return R.drawable.ic_cat_salary;
                case "Investments":     return R.drawable.ic_cat_investments;
                case "Part Time":       return R.drawable.ic_cat_parttime;
                case "Bonus":           return R.drawable.ic_cat_bonus;
                case "Allowance":       return R.drawable.ic_cat_allowance;
                case "Saving Goal":     return R.drawable.ic_cat_salary;
                case "Refund":          return R.drawable.ic_refund;
                default:
                    return "income".equals(type)
                            ? R.drawable.ic_cat_income_other
                            : R.drawable.ic_cat_other;
            }
        }
    }
}














