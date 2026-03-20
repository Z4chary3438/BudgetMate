package com.budgetmate.app.repositories;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.budgetmate.app.models.Transaction;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import java.util.ArrayList;
import java.util.List;

public class TransactionRepository {

    public TransactionRepository() {}
    public TransactionRepository(android.app.Application app) {}  // kept for compatibility

    private static final String COL = "transactions";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth     = FirebaseAuth.getInstance();

    // ── Helpers ──────────────────────────────────────────────────────────────

    private String uid() {
        return auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : "";
    }

    private com.google.firebase.firestore.CollectionReference col() {
        return db.collection("users").document(uid()).collection(COL);
    }

    // ── Write operations ──────────────────────────────────────────────────────

    public void insert(Transaction t) {
        col().document(String.valueOf(t.getId() != 0 ? t.getId() : System.currentTimeMillis()))
             .set(t.toMap());
    }

    public void update(Transaction t) {
        col().document(String.valueOf(t.getId())).set(t.toMap());
    }

    public void delete(Transaction t) {
        col().document(String.valueOf(t.getId())).delete();
    }

    public void deleteAll() {
        col().get().addOnSuccessListener(snap -> {
            for (var doc : snap.getDocuments()) doc.getReference().delete();
        });
    }

    public void deleteGoalExpenses(String goalName) {
        col().whereEqualTo("category", "Saving Goal")
             .get().addOnSuccessListener(snap -> {
                 for (var doc : snap.getDocuments()) {
                     String title = doc.getString("title");
                     if (title != null && title.startsWith(goalName + " ("))
                         doc.getReference().delete();
                 }
             });
    }

    /**
     * When withdrawing from a goal, find the most recent expense transaction
     * for that goal matching the exact amount and delete it.
     * This reverses the deposit without touching income.
     */
    public void deleteLatestMatchingExpense(String goalName, double amount) {
        col().whereEqualTo("category", "Saving Goal")
             .whereEqualTo("type", "expense")
             .get().addOnSuccessListener(snap -> {
                 // Find matching transactions — pick the most recent one
                 com.google.firebase.firestore.DocumentSnapshot best = null;
                 long bestDate = -1;
                 for (var doc : snap.getDocuments()) {
                     String title = doc.getString("title");
                     Double amt   = doc.getDouble("amount");
                     Long   date  = doc.getLong("date");
                     if (title != null && title.startsWith(goalName + " (")
                             && amt != null && Math.abs(amt - amount) < 0.001
                             && date != null && date > bestDate) {
                         best     = doc;
                         bestDate = date;
                     }
                 }
                 if (best != null) best.getReference().delete();
             });
    }

    // ── Read operations (LiveData wrappers around Firestore snapshots) ────────

    public LiveData<List<Transaction>> getAllTransactions() {
        MutableLiveData<List<Transaction>> ld = new MutableLiveData<>();
        col().orderBy("date", Query.Direction.DESCENDING)
             .addSnapshotListener((snap, e) -> {
                 if (snap == null) return;
                 List<Transaction> list = new ArrayList<>();
                 for (var doc : snap.getDocuments()) list.add(Transaction.fromMap(doc.getId(), doc.getData()));
                 ld.setValue(list);
             });
        return ld;
    }

    public LiveData<List<Transaction>> getRecentTransactions() {
        MutableLiveData<List<Transaction>> ld = new MutableLiveData<>();
        col().orderBy("date", Query.Direction.DESCENDING).limit(5)
             .addSnapshotListener((snap, e) -> {
                 if (snap == null) return;
                 List<Transaction> list = new ArrayList<>();
                 for (var doc : snap.getDocuments()) list.add(Transaction.fromMap(doc.getId(), doc.getData()));
                 ld.setValue(list);
             });
        return ld;
    }

    public LiveData<List<Transaction>> getByType(String type) {
        MutableLiveData<List<Transaction>> ld = new MutableLiveData<>();
        col().whereEqualTo("type", type)
             .orderBy("date", Query.Direction.DESCENDING)
             .addSnapshotListener((snap, e) -> {
                 if (snap == null) return;
                 List<Transaction> list = new ArrayList<>();
                 for (var doc : snap.getDocuments()) list.add(Transaction.fromMap(doc.getId(), doc.getData()));
                 ld.setValue(list);
             });
        return ld;
    }

    public LiveData<List<Transaction>> getByDateRange(long startDate, long endDate) {
        MutableLiveData<List<Transaction>> ld = new MutableLiveData<>();
        col().whereGreaterThanOrEqualTo("date", startDate)
             .whereLessThanOrEqualTo("date", endDate)
             .orderBy("date", Query.Direction.DESCENDING)
             .addSnapshotListener((snap, e) -> {
                 if (snap == null) return;
                 List<Transaction> list = new ArrayList<>();
                 for (var doc : snap.getDocuments()) list.add(Transaction.fromMap(doc.getId(), doc.getData()));
                 ld.setValue(list);
             });
        return ld;
    }

    public LiveData<Double> getTotalIncome() {
        MutableLiveData<Double> ld = new MutableLiveData<>(0.0);
        col().whereEqualTo("type", "income")
             .addSnapshotListener((snap, e) -> {
                 if (snap == null) return;
                 double sum = 0;
                 for (var doc : snap.getDocuments()) {
                     Double amt = doc.getDouble("amount");
                     if (amt != null) sum += amt;
                 }
                 ld.setValue(sum);
             });
        return ld;
    }

    public LiveData<Double> getTotalExpenses() {
        MutableLiveData<Double> ld = new MutableLiveData<>(0.0);
        col().whereEqualTo("type", "expense")
             .addSnapshotListener((snap, e) -> {
                 if (snap == null) return;
                 double sum = 0;
                 for (var doc : snap.getDocuments()) {
                     Double amt = doc.getDouble("amount");
                     if (amt != null) sum += amt;
                 }
                 ld.setValue(sum);
             });
        return ld;
    }
}
