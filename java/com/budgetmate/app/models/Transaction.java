package com.budgetmate.app.models;

import java.util.HashMap;
import java.util.Map;

public class Transaction {

    private int    id;         // used as Firestore doc ID
    private String title;
    private double amount;
    private String type;       // "income" or "expense"
    private String category;
    private long   date;
    private String note;

    public Transaction() {}

    public Transaction(String title, double amount, String type,
                       String category, long date, String note) {
        this.id       = (int)(System.currentTimeMillis() % Integer.MAX_VALUE);
        this.title    = title;
        this.amount   = amount;
        this.type     = type;
        this.category = category;
        this.date     = date;
        this.note     = note;
    }

    // ── Firestore serialization ───────────────────────────────────────────────

    public Map<String, Object> toMap() {
        Map<String, Object> m = new HashMap<>();
        m.put("id",       id);
        m.put("title",    title);
        m.put("amount",   amount);
        m.put("type",     type);
        m.put("category", category);
        m.put("date",     date);
        m.put("note",     note != null ? note : "");
        return m;
    }

    public static Transaction fromMap(String docId, Map<String, Object> m) {
        Transaction t = new Transaction();
        t.id       = m.get("id") instanceof Number ? ((Number) m.get("id")).intValue()
                   : docId.hashCode();
        t.title    = (String) m.getOrDefault("title", "");
        t.amount   = m.get("amount") instanceof Number ? ((Number) m.get("amount")).doubleValue() : 0;
        t.type     = (String) m.getOrDefault("type", "expense");
        t.category = (String) m.getOrDefault("category", "Other");
        t.date     = m.get("date") instanceof Number ? ((Number) m.get("date")).longValue() : 0;
        t.note     = (String) m.getOrDefault("note", "");
        return t;
    }

    // ── Getters & Setters ─────────────────────────────────────────────────────
    public int    getId()                    { return id; }
    public void   setId(int id)              { this.id = id; }
    public String getTitle()                 { return title; }
    public void   setTitle(String title)     { this.title = title; }
    public double getAmount()                { return amount; }
    public void   setAmount(double amount)   { this.amount = amount; }
    public String getType()                  { return type; }
    public void   setType(String type)       { this.type = type; }
    public String getCategory()              { return category; }
    public void   setCategory(String c)      { this.category = c; }
    public long   getDate()                  { return date; }
    public void   setDate(long date)         { this.date = date; }
    public String getNote()                  { return note; }
    public void   setNote(String note)       { this.note = note; }
}
