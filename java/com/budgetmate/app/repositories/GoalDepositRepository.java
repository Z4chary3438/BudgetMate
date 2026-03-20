package com.budgetmate.app.repositories;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.budgetmate.app.models.GoalDeposit;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import java.util.ArrayList;
import java.util.List;

public class GoalDepositRepository {

    public GoalDepositRepository() {}
    public GoalDepositRepository(android.app.Application app) {}  // kept for compatibility

    private static final String COL = "goal_deposits";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth     = FirebaseAuth.getInstance();

    private String uid() {
        return auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : "";
    }

    private com.google.firebase.firestore.CollectionReference col() {
        return db.collection("users").document(uid()).collection(COL);
    }

    public void insert(GoalDeposit d) {
        String docId = String.valueOf(System.currentTimeMillis()) + "_" + d.getGoalId();
        col().document(docId).set(d.toMap());
    }

    public void delete(GoalDeposit d) {
        if (d.getFirestoreId() != null) col().document(d.getFirestoreId()).delete();
    }

    public void deleteAllForGoal(int goalId) {
        col().whereEqualTo("goalId", goalId)
             .get().addOnSuccessListener(snap -> {
                 for (var doc : snap.getDocuments()) doc.getReference().delete();
             });
    }

    public void deleteAll() {
        col().get().addOnSuccessListener(snap -> {
            for (var doc : snap.getDocuments()) doc.getReference().delete();
        });
    }

    public LiveData<List<GoalDeposit>> getDepositsForGoal(int goalId) {
        MutableLiveData<List<GoalDeposit>> ld = new MutableLiveData<>();
        col().whereEqualTo("goalId", goalId)
             .orderBy("date", Query.Direction.DESCENDING)
             .addSnapshotListener((snap, e) -> {
                 if (snap == null) return;
                 List<GoalDeposit> list = new ArrayList<>();
                 for (var doc : snap.getDocuments())
                     list.add(GoalDeposit.fromMap(doc.getId(), doc.getData()));
                 ld.setValue(list);
             });
        return ld;
    }
}
