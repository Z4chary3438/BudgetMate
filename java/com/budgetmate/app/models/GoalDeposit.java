package com.budgetmate.app.models;

import java.util.HashMap;
import java.util.Map;

public class GoalDeposit {

    private int    id;
    private String firestoreId;
    private int    goalId;
    private double amount;
    private String source;
    private long   date;

    public GoalDeposit() {}

    public GoalDeposit(int goalId, double amount, String source, long date) {
        this.firestoreId = String.valueOf(System.currentTimeMillis()) + "_" + goalId;
        this.id          = firestoreId.hashCode();
        this.goalId      = goalId;
        this.amount      = amount;
        this.source      = source;
        this.date        = date;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new HashMap<>();
        m.put("id",          id);
        m.put("firestoreId", firestoreId);
        m.put("goalId",      goalId);
        m.put("amount",      amount);
        m.put("source",      source != null ? source : "Wallet");
        m.put("date",        date);
        return m;
    }

    public static GoalDeposit fromMap(String docId, Map<String, Object> m) {
        GoalDeposit d = new GoalDeposit();
        d.firestoreId = docId;
        d.id          = m.get("id") instanceof Number ? ((Number) m.get("id")).intValue()
                      : docId.hashCode();
        d.goalId      = m.get("goalId") instanceof Number ? ((Number) m.get("goalId")).intValue() : 0;
        d.amount      = m.get("amount") instanceof Number ? ((Number) m.get("amount")).doubleValue() : 0;
        d.source      = (String) m.getOrDefault("source", "Wallet");
        d.date        = m.get("date") instanceof Number ? ((Number) m.get("date")).longValue() : 0;
        return d;
    }

    public int    getId()             { return id; }
    public void   setId(int id)       { this.id = id; }
    public String getFirestoreId()    { return firestoreId; }
    public void   setFirestoreId(String v) { this.firestoreId = v; }
    public int    getGoalId()         { return goalId; }
    public void   setGoalId(int v)    { this.goalId = v; }
    public double getAmount()         { return amount; }
    public void   setAmount(double v) { this.amount = v; }
    public String getSource()         { return source; }
    public void   setSource(String v) { this.source = v; }
    public long   getDate()           { return date; }
    public void   setDate(long v)     { this.date = v; }
}
