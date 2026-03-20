package com.budgetmate.app.models;

import java.util.HashMap;
import java.util.Map;

public class Budget {

    private int    id;
    private String category;
    private String customLabel;
    private double limitAmount;
    private double spentAmount;
    private int    month;
    private int    year;

    public Budget() {}

    public Budget(String category, String customLabel,
                  double limitAmount, int month, int year) {
        this.id          = (int)(System.currentTimeMillis() % Integer.MAX_VALUE);
        this.category    = category;
        this.customLabel = customLabel;
        this.limitAmount = limitAmount;
        this.spentAmount = 0;
        this.month       = month;
        this.year        = year;
    }

    public boolean isExceeded()        { return spentAmount > limitAmount; }
    public double  getRemainingAmount(){ return limitAmount - spentAmount; }
    public int     getProgressPercent(){
        if (limitAmount == 0) return 0;
        return (int) Math.min((spentAmount / limitAmount) * 100, 100);
    }

    // ── Firestore serialization ───────────────────────────────────────────────

    public Map<String, Object> toMap() {
        Map<String, Object> m = new HashMap<>();
        m.put("id",          id);
        m.put("category",    category);
        m.put("customLabel", customLabel != null ? customLabel : "");
        m.put("limitAmount", limitAmount);
        m.put("spentAmount", spentAmount);
        m.put("month",       month);
        m.put("year",        year);
        return m;
    }

    public static Budget fromMap(String docId, Map<String, Object> m) {
        Budget b = new Budget();
        b.id          = m.get("id") instanceof Number ? ((Number) m.get("id")).intValue()
                      : docId.hashCode();
        b.category    = (String) m.getOrDefault("category", "Other");
        b.customLabel = (String) m.getOrDefault("customLabel", "");
        b.limitAmount = m.get("limitAmount") instanceof Number ? ((Number) m.get("limitAmount")).doubleValue() : 0;
        b.spentAmount = m.get("spentAmount") instanceof Number ? ((Number) m.get("spentAmount")).doubleValue() : 0;
        b.month       = m.get("month") instanceof Number ? ((Number) m.get("month")).intValue() : 1;
        b.year        = m.get("year")  instanceof Number ? ((Number) m.get("year")).intValue()  : 2024;
        return b;
    }

    // ── Getters & Setters ─────────────────────────────────────────────────────
    public int    getId()                        { return id; }
    public void   setId(int id)                  { this.id = id; }
    public String getCategory()                  { return category; }
    public void   setCategory(String c)          { this.category = c; }
    public String getCustomLabel()               { return customLabel; }
    public void   setCustomLabel(String v)       { this.customLabel = v; }
    public double getLimitAmount()               { return limitAmount; }
    public void   setLimitAmount(double v)       { this.limitAmount = v; }
    public double getSpentAmount()               { return spentAmount; }
    public void   setSpentAmount(double v)       { this.spentAmount = v; }
    public int    getMonth()                     { return month; }
    public void   setMonth(int v)                { this.month = v; }
    public int    getYear()                      { return year; }
    public void   setYear(int v)                 { this.year = v; }
}
