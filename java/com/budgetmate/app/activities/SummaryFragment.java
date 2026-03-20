package com.budgetmate.app.activities;

import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.budgetmate.app.R;
import com.budgetmate.app.databinding.FragmentSummaryBinding;
import com.budgetmate.app.models.Transaction;
import com.budgetmate.app.viewmodels.TransactionViewModel;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.*;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import java.text.SimpleDateFormat;
import java.util.*;

public class SummaryFragment extends Fragment {

    private FragmentSummaryBinding binding;
    private TransactionViewModel viewModel;
    private List<Transaction> allTransactions = new ArrayList<>();

    // Filter modes: "weekly", "monthly", "yearly"
    private String donutMode = "weekly";
    private String pieMode   = "weekly";
    private String lineMode  = "weekly";

    // Period offsets (0 = current, -1 = previous, etc.)
    private int donutOffset     = 0;
    private int pieOffset       = 0;
    private int lineMonthOffset = 0; // for weekly line chart month navigation
    private int lineOffset      = 0; // for monthly/yearly line chart navigation

    private static final String[] MONTH_SHORT = {
            "Jan","Feb","Mar","Apr","May","Jun",
            "Jul","Aug","Sep","Oct","Nov","Dec"
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSummaryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(TransactionViewModel.class);

        viewModel.getAllTransactions().observe(getViewLifecycleOwner(), transactions -> {
            allTransactions = transactions != null ? transactions : new ArrayList<>();
            refreshAll();
        });

        wireDonutFilters();
        wirePieFilters();
        wireLineFilters();
    }

    // ─── Wire filters ─────────────────────────────────────────────────────────

    private void wireDonutFilters() {
        binding.btnDonutWeekly.setOnClickListener(v -> { donutMode = "weekly";  donutOffset = 0; refreshDonut(); updateDonutFilterUI(); });
        binding.btnDonutMonthly.setOnClickListener(v -> { donutMode = "monthly"; donutOffset = 0; refreshDonut(); updateDonutFilterUI(); });
        binding.btnDonutYearly.setOnClickListener(v -> { donutMode = "yearly";  donutOffset = 0; refreshDonut(); updateDonutFilterUI(); });
        binding.btnDonutPrev.setOnClickListener(v -> { donutOffset--; refreshDonut(); });
        binding.btnDonutNext.setOnClickListener(v -> { if (donutOffset < 0) { donutOffset++; refreshDonut(); } });
    }

    private void wirePieFilters() {
        binding.btnPieWeekly.setOnClickListener(v -> { pieMode = "weekly";  pieOffset = 0; refreshPie(); updatePieFilterUI(); });
        binding.btnPieMonthly.setOnClickListener(v -> { pieMode = "monthly"; pieOffset = 0; refreshPie(); updatePieFilterUI(); });
        binding.btnPieYearly.setOnClickListener(v -> { pieMode = "yearly";  pieOffset = 0; refreshPie(); updatePieFilterUI(); });
        binding.btnPiePrev.setOnClickListener(v -> { pieOffset--; refreshPie(); });
        binding.btnPieNext.setOnClickListener(v -> { if (pieOffset < 0) { pieOffset++; refreshPie(); } });
    }

    private void wireLineFilters() {
        binding.btnLineWeekly.setOnClickListener(v -> {
            lineMode = "weekly";
            lineMonthOffset = 0;
            binding.layoutLineMonthNav.setVisibility(View.VISIBLE);
            refreshLine();
            updateLineFilterUI();
        });
        binding.btnLineMonthly.setOnClickListener(v -> {
            lineMode = "monthly";
            binding.layoutLineMonthNav.setVisibility(View.GONE);
            refreshLine();
            updateLineFilterUI();
        });
        binding.btnLineYearly.setOnClickListener(v -> {
            lineMode = "yearly";
            binding.layoutLineMonthNav.setVisibility(View.GONE);
            refreshLine();
            updateLineFilterUI();
        });

        // Month navigator for weekly mode
        binding.btnLineMonthPrev.setOnClickListener(v -> {
            lineMonthOffset--;
            refreshLine();
        });
        binding.btnLineMonthNext.setOnClickListener(v -> {
            if (lineMonthOffset < 0) {
                lineMonthOffset++;
                refreshLine();
            }
        });
    }

    private void refreshAll() {
        refreshDonut();
        refreshPie();
        refreshLine();
        updateDonutFilterUI();
        updatePieFilterUI();
        updateLineFilterUI();
    }

    // ─── Period label + range ─────────────────────────────────────────────────

    /** Returns [startMillis, endMillis] and sets the period label TextView */
    private long[] getRangeAndLabel(String mode, int offset, TextView labelView) {
        Calendar now = Calendar.getInstance();
        Calendar start = Calendar.getInstance();
        Calendar end   = Calendar.getInstance();

        if ("weekly".equals(mode)) {
            // Week 1 = days 1–7, Week 2 = 8–14, Week 3 = 15–21, Week 4 = 22–end
            // Current week = whichever week of current month we're in, offset goes back
            // Find which week of the month today is
            int todayDom = now.get(Calendar.DAY_OF_MONTH);
            int currentWeekNum = (todayDom - 1) / 7; // 0-based: 0=wk1, 1=wk2 etc

            // Apply offset — each offset steps back one week, across months if needed
            Calendar anchor = (Calendar) now.clone();
            anchor.add(Calendar.WEEK_OF_YEAR, offset); // offset is ≤ 0

            int anchorYear  = anchor.get(Calendar.YEAR);
            int anchorMonth = anchor.get(Calendar.MONTH);
            int anchorDom   = anchor.get(Calendar.DAY_OF_MONTH);
            int weekNum     = (anchorDom - 1) / 7; // 0-based

            int weekStart = weekNum * 7 + 1;
            int weekEnd   = Math.min(weekStart + 6,
                    getMaxDay(anchorYear, anchorMonth));

            start.set(anchorYear, anchorMonth, weekStart, 0, 0, 0);
            start.set(Calendar.MILLISECOND, 0);
            end.set(anchorYear, anchorMonth, weekEnd, 23, 59, 59);
            end.set(Calendar.MILLISECOND, 999);

            String label = "Week " + (weekNum + 1) + "  •  "
                    + MONTH_SHORT[anchorMonth] + " " + anchorYear;
            labelView.setText(label);

        } else if ("monthly".equals(mode)) {
            Calendar anchor = (Calendar) now.clone();
            anchor.add(Calendar.MONTH, offset);
            int y = anchor.get(Calendar.YEAR);
            int m = anchor.get(Calendar.MONTH);

            start.set(y, m, 1, 0, 0, 0);
            start.set(Calendar.MILLISECOND, 0);
            end.set(y, m, getMaxDay(y, m), 23, 59, 59);
            end.set(Calendar.MILLISECOND, 999);

            // Label: "This Month", "Last Month", or "Jan 2025"
            int nowY = now.get(Calendar.YEAR), nowM = now.get(Calendar.MONTH);
            String label;
            if (y == nowY && m == nowM)            label = "This Month";
            else if (offset == -1)                  label = "Last Month";
            else                                    label = MONTH_SHORT[m] + " " + y;
            labelView.setText(label);

        } else { // yearly
            Calendar anchor = (Calendar) now.clone();
            anchor.add(Calendar.YEAR, offset);
            int y = anchor.get(Calendar.YEAR);

            start.set(y, Calendar.JANUARY, 1, 0, 0, 0);
            start.set(Calendar.MILLISECOND, 0);
            end.set(y, Calendar.DECEMBER, 31, 23, 59, 59);
            end.set(Calendar.MILLISECOND, 999);

            int nowY = now.get(Calendar.YEAR);
            String label;
            if (y == nowY)         label = "This Year";
            else if (offset == -1) label = "Last Year";
            else                   label = String.valueOf(y);
            labelView.setText(label);
        }

        // Disable next button if we're already at current period
        // (handled by offset < 0 check in wire methods)
        return new long[]{ start.getTimeInMillis(), end.getTimeInMillis() };
    }

    private int getMaxDay(int year, int month) {
        Calendar c = Calendar.getInstance();
        c.set(year, month, 1);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    /** Filter transactions to a date range */
    private List<Transaction> filterByRange(long start, long end) {
        List<Transaction> result = new ArrayList<>();
        for (Transaction t : allTransactions) {
            if (t.getDate() >= start && t.getDate() <= end) result.add(t);
        }
        return result;
    }

    private static final int[] DONUT_COLORS = {
            0xFFFFC14E, 0xFF7C6CF8, 0xFF38B6FF, 0xFFFF6B6B,
            0xFF00E5A0, 0xFFC084FC, 0xFFF97316, 0xFF06B6D4
    };

    private void refreshDonut() {
        long[] range = getRangeAndLabel(donutMode, donutOffset, binding.tvDonutPeriod);
        List<Transaction> filtered = filterByRange(range[0], range[1]);

        binding.btnDonutNext.setAlpha(donutOffset < 0 ? 1f : 0.3f);

        Map<String, Float> categoryMap = new LinkedHashMap<>();
        for (Transaction t : filtered) {
            if ("expense".equals(t.getType())) {
                categoryMap.merge(t.getCategory(), (float) t.getAmount(), Float::sum);
            }
        }

        binding.donutLegend.removeAllViews();

        if (categoryMap.isEmpty()) {
            binding.donutChart.clear();
            binding.donutChart.setNoDataText("No expenses for this period");
            binding.donutChart.setNoDataTextColor(Color.LTGRAY);
            binding.donutChart.invalidate();
            return;
        }

        // Compute total for percentages
        float total = 0;
        for (float v : categoryMap.values()) total += v;

        List<PieEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Float> e : categoryMap.entrySet()) {
            entries.add(new PieEntry(e.getValue(), ""));  // empty label — we draw our own
        }

        PieDataSet ds = new PieDataSet(entries, "");
        ds.setColors(DONUT_COLORS);
        ds.setDrawValues(false);   // hide value labels on slices
        ds.setSliceSpace(2f);

        binding.donutChart.setData(new PieData(ds));
        binding.donutChart.setHoleRadius(55f);
        binding.donutChart.setTransparentCircleRadius(60f);
        binding.donutChart.setHoleColor(isNightMode() ? Color.parseColor("#161F30") : Color.parseColor("#F0FBF4"));
        binding.donutChart.getDescription().setEnabled(false);
        binding.donutChart.setCenterText("Expenses");
        binding.donutChart.setCenterTextColor(isNightMode() ? Color.WHITE : Color.parseColor("#0D2B1E"));
        binding.donutChart.setCenterTextSize(11f);
        binding.donutChart.getLegend().setEnabled(false);   // disable built-in legend
        binding.donutChart.setBackgroundColor(Color.TRANSPARENT);
        binding.donutChart.setDrawEntryLabels(false);       // no labels on slices
        binding.donutChart.animateY(800);
        binding.donutChart.invalidate();

        // Build custom side legend
        int colorIdx = 0;
        for (Map.Entry<String, Float> e : categoryMap.entrySet()) {
            int color = DONUT_COLORS[colorIdx % DONUT_COLORS.length];
            float pct = (e.getValue() / total) * 100f;
            binding.donutLegend.addView(buildLegendRow(e.getKey(), pct, color));
            colorIdx++;
        }
    }

    private android.view.View buildLegendRow(String label, float pct, int color) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(requireContext());
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.LinearLayout.LayoutParams rp =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 0, 0, dp(6));
        row.setLayoutParams(rp);

        // Color dot
        android.view.View dot = new android.view.View(requireContext());
        android.widget.LinearLayout.LayoutParams dp8 =
                new android.widget.LinearLayout.LayoutParams(dp(8), dp(8));
        dp8.setMarginEnd(dp(6));
        dot.setLayoutParams(dp8);
        android.graphics.drawable.GradientDrawable circle =
                new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(color);
        dot.setBackground(circle);

        // Category name
        android.widget.TextView tvName = new android.widget.TextView(requireContext());
        tvName.setText(label);
        tvName.setTextColor(isNightMode() ? Color.parseColor("#F0F4FF") : Color.parseColor("#0D2B1E"));
        tvName.setTextSize(10f);
        android.widget.LinearLayout.LayoutParams nameLp =
                new android.widget.LinearLayout.LayoutParams(0,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tvName.setLayoutParams(nameLp);
        tvName.setMaxLines(1);
        tvName.setEllipsize(android.text.TextUtils.TruncateAt.END);

        // Percentage
        android.widget.TextView tvPct = new android.widget.TextView(requireContext());
        tvPct.setText(String.format(java.util.Locale.getDefault(), "%.1f%%", pct));
        tvPct.setTextColor(isNightMode() ? Color.parseColor("#6B7A99") : Color.parseColor("#4A7A62"));
        tvPct.setTextSize(10f);

        row.addView(dot);
        row.addView(tvName);
        row.addView(tvPct);
        return row;
    }

    private int dp(int dp) {
        return Math.round(dp * requireContext().getResources().getDisplayMetrics().density);
    }

    // ─── Pie Chart ────────────────────────────────────────────────────────────

    private void refreshPie() {
        long[] range = getRangeAndLabel(pieMode, pieOffset, binding.tvPiePeriod);
        List<Transaction> filtered = filterByRange(range[0], range[1]);

        binding.btnPieNext.setAlpha(pieOffset < 0 ? 1f : 0.3f);
        binding.pieLegend.removeAllViews();

        double totalIncome = 0;
        Map<String, Float> expenseMap = new LinkedHashMap<>();
        for (Transaction t : filtered) {
            if ("income".equals(t.getType())) {
                totalIncome += t.getAmount();
            } else {
                expenseMap.merge(t.getCategory(), (float) t.getAmount(), Float::sum);
            }
        }

        if (totalIncome == 0 && expenseMap.isEmpty()) {
            binding.pieChart.clear();
            binding.pieChart.setNoDataText("No data for this period");
            binding.pieChart.setNoDataTextColor(Color.LTGRAY);
            binding.pieChart.invalidate();
            return;
        }

        // Build entries: Income first, then each expense category
        List<PieEntry> entries  = new ArrayList<>();
        List<Integer>  colors   = new ArrayList<>();
        List<String>   labels   = new ArrayList<>();
        List<Float>    amounts  = new ArrayList<>();

        if (totalIncome > 0) {
            entries.add(new PieEntry((float) totalIncome, ""));
            colors.add(Color.parseColor("#00E5A0"));
            labels.add("Income");
            amounts.add((float) totalIncome);
        }

        int colorIdx = 0;
        for (Map.Entry<String, Float> e : expenseMap.entrySet()) {
            entries.add(new PieEntry(e.getValue(), ""));
            colors.add(DONUT_COLORS[colorIdx % DONUT_COLORS.length]);
            labels.add(e.getKey());
            amounts.add(e.getValue());
            colorIdx++;
        }

        float total = 0;
        for (float a : amounts) total += a;

        int[] colorArr = new int[colors.size()];
        for (int i = 0; i < colors.size(); i++) colorArr[i] = colors.get(i);

        PieDataSet ds = new PieDataSet(entries, "");
        ds.setColors(colorArr);
        ds.setDrawValues(false);
        ds.setSliceSpace(2f);

        binding.pieChart.setData(new PieData(ds));
        binding.pieChart.setHoleRadius(50f);
        binding.pieChart.setHoleColor(isNightMode() ? Color.parseColor("#161F30") : Color.parseColor("#F0FBF4"));
        binding.pieChart.getDescription().setEnabled(false);
        binding.pieChart.getLegend().setEnabled(false);
        binding.pieChart.setDrawEntryLabels(false);
        binding.pieChart.setCenterText("Income");
        binding.pieChart.setCenterTextColor(isNightMode() ? Color.WHITE : Color.parseColor("#0D2B1E"));
        binding.pieChart.setCenterTextSize(12f);
        binding.pieChart.setBackgroundColor(Color.TRANSPARENT);
        binding.pieChart.animateY(800);
        binding.pieChart.invalidate();

        // Custom side legend
        for (int i = 0; i < labels.size(); i++) {
            float pct = (amounts.get(i) / total) * 100f;
            binding.pieLegend.addView(buildLegendRow(labels.get(i), pct, colorArr[i]));
        }
    }

    // ─── Line Chart ───────────────────────────────────────────────────────────

    private void refreshLine() {
        Calendar now = Calendar.getInstance();
        List<Entry> incomeEntries  = new ArrayList<>();
        List<Entry> expenseEntries = new ArrayList<>();
        String[] labels = new String[4];

        if ("weekly".equals(lineMode)) {
            // Navigate to selected month
            Calendar anchor = Calendar.getInstance();
            anchor.add(Calendar.MONTH, lineMonthOffset);
            int selYear  = anchor.get(Calendar.YEAR);
            int selMonth = anchor.get(Calendar.MONTH);
            int maxDay   = getMaxDay(selYear, selMonth);

            // Update month/year label
            String[] MONTH_FULL = { "January","February","March","April","May","June",
                    "July","August","September","October","November","December" };
            binding.tvLineMonthLabel.setText(MONTH_FULL[selMonth] + " " + selYear);

            // Disable next arrow if already on current month
            Calendar now2 = Calendar.getInstance();
            boolean isCurrentMonth = selYear  == now2.get(Calendar.YEAR)
                    && selMonth == now2.get(Calendar.MONTH);
            binding.btnLineMonthNext.setAlpha(isCurrentMonth ? 0.3f : 1f);

            // 4 fixed week buckets
            int[][] weeks = {
                    {1,  7},
                    {8,  14},
                    {15, 21},
                    {22, maxDay}
            };
            labels = new String[]{"Week 1", "Week 2", "Week 3", "Week 4"};

            for (int w = 0; w < 4; w++) {
                Calendar s = Calendar.getInstance();
                s.set(selYear, selMonth, weeks[w][0], 0, 0, 0);
                s.set(Calendar.MILLISECOND, 0);
                Calendar e = Calendar.getInstance();
                e.set(selYear, selMonth, weeks[w][1], 23, 59, 59);
                e.set(Calendar.MILLISECOND, 999);

                float inc = 0, exp = 0;
                for (Transaction t : allTransactions) {
                    if (t.getDate() >= s.getTimeInMillis() && t.getDate() <= e.getTimeInMillis()) {
                        if ("income".equals(t.getType())) inc += t.getAmount();
                        else exp += t.getAmount();
                    }
                }
                incomeEntries.add(new Entry(w, inc));
                expenseEntries.add(new Entry(w, exp));
            }

        } else if ("monthly".equals(lineMode)) {
            // From oldest transaction's month → current month
            Calendar now2 = Calendar.getInstance();
            int nowYear  = now2.get(Calendar.YEAR);
            int nowMonth = now2.get(Calendar.MONTH);

            // Find oldest transaction date
            long oldest = System.currentTimeMillis();
            for (Transaction t : allTransactions) {
                if (t.getDate() < oldest) oldest = t.getDate();
            }
            Calendar oldestCal = Calendar.getInstance();
            oldestCal.setTimeInMillis(oldest);
            int startYear  = oldestCal.get(Calendar.YEAR);
            int startMonth = oldestCal.get(Calendar.MONTH);

            // Build list of all months from oldest → now
            List<String> labelList = new ArrayList<>();
            int idx = 0;
            int y = startYear, m = startMonth;
            while (y < nowYear || (y == nowYear && m <= nowMonth)) {
                Calendar s = Calendar.getInstance(); s.set(y, m, 1, 0, 0, 0); s.set(Calendar.MILLISECOND, 0);
                Calendar e = Calendar.getInstance(); e.set(y, m, getMaxDay(y, m), 23, 59, 59); e.set(Calendar.MILLISECOND, 999);

                float inc = 0, exp = 0;
                for (Transaction t : allTransactions) {
                    if (t.getDate() >= s.getTimeInMillis() && t.getDate() <= e.getTimeInMillis()) {
                        if ("income".equals(t.getType())) inc += t.getAmount();
                        else exp += t.getAmount();
                    }
                }
                incomeEntries.add(new Entry(idx, inc));
                expenseEntries.add(new Entry(idx, exp));
                labelList.add(MONTH_SHORT[m] + "\n" + (y % 100));
                idx++;

                m++;
                if (m > 11) { m = 0; y++; }
            }
            labels = labelList.toArray(new String[0]);

        } else { // yearly
            // From oldest transaction's year → current year
            Calendar now2 = Calendar.getInstance();
            int nowYear = now2.get(Calendar.YEAR);

            long oldest = System.currentTimeMillis();
            for (Transaction t : allTransactions) {
                if (t.getDate() < oldest) oldest = t.getDate();
            }
            Calendar oldestCal = Calendar.getInstance();
            oldestCal.setTimeInMillis(oldest);
            int startYear = oldestCal.get(Calendar.YEAR);

            List<String> labelList = new ArrayList<>();
            int idx = 0;
            for (int y = startYear; y <= nowYear; y++) {
                Calendar s = Calendar.getInstance(); s.set(y, Calendar.JANUARY, 1, 0, 0, 0); s.set(Calendar.MILLISECOND, 0);
                Calendar e = Calendar.getInstance(); e.set(y, Calendar.DECEMBER, 31, 23, 59, 59); e.set(Calendar.MILLISECOND, 999);

                float inc = 0, exp = 0;
                for (Transaction t : allTransactions) {
                    if (t.getDate() >= s.getTimeInMillis() && t.getDate() <= e.getTimeInMillis()) {
                        if ("income".equals(t.getType())) inc += t.getAmount();
                        else exp += t.getAmount();
                    }
                }
                incomeEntries.add(new Entry(idx, inc));
                expenseEntries.add(new Entry(idx, exp));
                labelList.add(String.valueOf(y));
                idx++;
            }
            labels = labelList.toArray(new String[0]);
        }

        LineDataSet incomeSet  = buildLineSet(incomeEntries,  "Income",   "#00E5A0");
        LineDataSet expenseSet = buildLineSet(expenseEntries, "Expenses", "#FF6B6B");

        binding.lineChart.setData(new LineData(incomeSet, expenseSet));
        binding.lineChart.getDescription().setEnabled(false);
        binding.lineChart.getXAxis().setTextColor(Color.LTGRAY);
        binding.lineChart.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        binding.lineChart.getXAxis().setGranularity(1f);
        binding.lineChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        binding.lineChart.getAxisLeft().setTextColor(Color.LTGRAY);
        binding.lineChart.getAxisRight().setEnabled(false);
        binding.lineChart.getLegend().setTextColor(Color.LTGRAY);
        binding.lineChart.setBackgroundColor(Color.TRANSPARENT);

        // Enable drag/scroll for monthly and yearly, lock for weekly
        boolean scrollable = "monthly".equals(lineMode) || "yearly".equals(lineMode);
        binding.lineChart.setDragEnabled(scrollable);
        binding.lineChart.setScaleEnabled(false);
        binding.lineChart.setPinchZoom(false);

        if (scrollable && labels.length > 4) {
            // Show 4 points at a time, start scrolled to the rightmost (most recent)
            binding.lineChart.setVisibleXRangeMaximum(4f);
            binding.lineChart.moveViewToX(labels.length - 1);
        } else {
            binding.lineChart.setVisibleXRangeMaximum(labels.length);
        }

        binding.lineChart.animateXY(800, 800);
        binding.lineChart.invalidate();
    }

    private LineDataSet buildLineSet(List<Entry> entries, String label, String hex) {
        LineDataSet ds = new LineDataSet(entries, label);
        int color = Color.parseColor(hex);
        ds.setColor(color);
        ds.setCircleColor(color);
        ds.setLineWidth(2.5f);
        ds.setCircleRadius(4f);
        ds.setDrawFilled(true);
        ds.setFillColor(color);
        ds.setFillAlpha(25);
        ds.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        ds.setValueTextColor(Color.TRANSPARENT);
        return ds;
    }

    // ─── Filter UI highlight helpers ─────────────────────────────────────────

    private void setFilterUI(TextView weekly, TextView monthly, TextView yearly, String active) {
        boolean night = isNightMode();
        // Selected: dark green (light) / teal (night) — both use white text
        int activeText   = Color.WHITE;
        // Unselected text: muted green (light) / muted blue-grey (night)
        int mutedText    = night ? Color.parseColor("#6B7A99") : Color.parseColor("#4A7A62");

        weekly.setBackgroundResource(  "weekly".equals(active)  ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);
        monthly.setBackgroundResource( "monthly".equals(active) ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);
        yearly.setBackgroundResource(  "yearly".equals(active)  ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);

        weekly.setTextColor(  "weekly".equals(active)  ? activeText : mutedText);
        monthly.setTextColor( "monthly".equals(active) ? activeText : mutedText);
        yearly.setTextColor(  "yearly".equals(active)  ? activeText : mutedText);
    }

    private boolean isNightMode() {
        int nightModeFlags = requireContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
    }

    private void updateDonutFilterUI() {
        setFilterUI(binding.btnDonutWeekly, binding.btnDonutMonthly, binding.btnDonutYearly, donutMode);
    }

    private void updatePieFilterUI() {
        setFilterUI(binding.btnPieWeekly, binding.btnPieMonthly, binding.btnPieYearly, pieMode);
    }

    private void updateLineFilterUI() {
        setFilterUI(binding.btnLineWeekly, binding.btnLineMonthly, binding.btnLineYearly, lineMode);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}