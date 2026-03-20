package com.budgetmate.app.models;

import java.util.HashMap;
import java.util.Map;

public class SavingGoal {

    private int     id;
    private String  firestoreId;   // Firestore document ID (replaces Room PrimaryKey)
    private String  name;
    private double  targetAmount;
    private double  savedAmount;
    private long    deadline;
    private String  emoji;
    private boolean isCompleted;
    private long    completedDate;
    private String  source;

    public SavingGoal() {}

    public SavingGoal(String name, double targetAmount, long deadline, String emoji) {
        this.firestoreId   = String.valueOf(System.currentTimeMillis());
        this.id            = firestoreId.hashCode();
        this.name          = name;
        this.targetAmount  = targetAmount;
        this.savedAmount   = 0;
        this.deadline      = deadline;
        this.emoji         = emoji;
        this.isCompleted   = false;
        this.completedDate = 0;
        this.source        = "Wallet";
    }

    public int  getProgressPercent() {
        if (targetAmount == 0) return 0;
        return (int) Math.min((savedAmount / targetAmount) * 100, 100);
    }

    public double getRemainingAmount() {
        return Math.max(0, targetAmount - savedAmount);
    }

    // ── Firestore serialization ───────────────────────────────────────────────

    public Map<String, Object> toMap() {
        Map<String, Object> m = new HashMap<>();
        m.put("id",            id);
        m.put("firestoreId",   firestoreId);
        m.put("name",          name);
        m.put("targetAmount",  targetAmount);
        m.put("savedAmount",   savedAmount);
        m.put("deadline",      deadline);
        m.put("emoji",         emoji != null ? emoji : "");
        m.put("completed",     isCompleted);
        m.put("completedDate", completedDate);
        m.put("source",        source != null ? source : "Wallet");
        return m;
    }

    public static SavingGoal fromMap(String docId, Map<String, Object> m) {
        SavingGoal g = new SavingGoal();
        g.firestoreId   = docId;
        g.id            = m.get("id") instanceof Number ? ((Number) m.get("id")).intValue()
                        : docId.hashCode();
        g.name          = (String) m.getOrDefault("name", "");
        g.targetAmount  = m.get("targetAmount")  instanceof Number ? ((Number) m.get("targetAmount")).doubleValue()  : 0;
        g.savedAmount   = m.get("savedAmount")   instanceof Number ? ((Number) m.get("savedAmount")).doubleValue()   : 0;
        g.deadline      = m.get("deadline")      instanceof Number ? ((Number) m.get("deadline")).longValue()      : 0;
        g.emoji         = (String) m.getOrDefault("emoji", "");
        g.isCompleted   = Boolean.TRUE.equals(m.get("completed"));
        g.completedDate = m.get("completedDate") instanceof Number ? ((Number) m.get("completedDate")).longValue() : 0;
        g.source        = (String) m.getOrDefault("source", "Wallet");
        return g;
    }

    // ── Getters & Setters ─────────────────────────────────────────────────────
    public int     getId()                   { return id; }
    public void    setId(int id)             { this.id = id; }
    public String  getFirestoreId()          { return firestoreId; }
    public void    setFirestoreId(String v)  { this.firestoreId = v; }
    public String  getName()                 { return name; }
    public void    setName(String n)         { this.name = n; }
    public double  getTargetAmount()         { return targetAmount; }
    public void    setTargetAmount(double v) { this.targetAmount = v; }
    public double  getSavedAmount()          { return savedAmount; }
    public void    setSavedAmount(double v)  { this.savedAmount = v; }
    public long    getDeadline()             { return deadline; }
    public void    setDeadline(long v)       { this.deadline = v; }
    public String  getEmoji()                { return emoji; }
    public void    setEmoji(String v)        { this.emoji = v; }
    public boolean isCompleted()             { return isCompleted; }
    public void    setCompleted(boolean v)   { this.isCompleted = v; }
    public long    getCompletedDate()        { return completedDate; }
    public void    setCompletedDate(long v)  { this.completedDate = v; }
    public String  getSource()               { return source != null ? source : "Wallet"; }
    public void    setSource(String v)       { this.source = v; }
}
