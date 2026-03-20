package com.budgetmate.app.repositories;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.budgetmate.app.models.Budget;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import java.util.ArrayList;
import java.util.List;

public class BudgetRepository {

    public BudgetRepository() {}
    public BudgetRepository(android.app.Application app) {}  // kept for compatibility

    private static final String COL = "budgets";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth     = FirebaseAuth.getInstance();

    private String uid() {
        return auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : "";
    }

    private com.google.firebase.firestore.CollectionReference col() {
        return db.collection("users").document(uid()).collection(COL);
    }

    public void insert(Budget b) {
        col().document(String.valueOf(b.getId() != 0 ? b.getId() : System.currentTimeMillis()))
             .set(b.toMap());
    }

    public void update(Budget b) {
        col().document(String.valueOf(b.getId())).set(b.toMap());
    }

    public void delete(Budget b) {
        col().document(String.valueOf(b.getId())).delete();
    }

    public void deleteAll() {
        col().get().addOnSuccessListener(snap -> {
            for (var doc : snap.getDocuments()) doc.getReference().delete();
        });
    }

    public LiveData<List<Budget>> getBudgetsByMonth(int month, int year) {
        MutableLiveData<List<Budget>> ld = new MutableLiveData<>();
        col().whereEqualTo("month", month).whereEqualTo("year", year)
             .addSnapshotListener((snap, e) -> {
                 if (snap == null) return;
                 List<Budget> list = new ArrayList<>();
                 for (var doc : snap.getDocuments()) list.add(Budget.fromMap(doc.getId(), doc.getData()));
                 ld.setValue(list);
             });
        return ld;
    }

    public LiveData<List<Budget>> getAllBudgets() {
        MutableLiveData<List<Budget>> ld = new MutableLiveData<>();
        col().addSnapshotListener((snap, e) -> {
            if (snap == null) return;
            List<Budget> list = new ArrayList<>();
            for (var doc : snap.getDocuments()) list.add(Budget.fromMap(doc.getId(), doc.getData()));
            ld.setValue(list);
        });
        return ld;
    }
}
