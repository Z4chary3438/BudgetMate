package com.budgetmate.app.repositories;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.budgetmate.app.models.SavingGoal;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

public class SavingGoalRepository {

    public SavingGoalRepository() {}
    public SavingGoalRepository(android.app.Application app) {}

    private static final String COL = "saving_goals";

    private final FirebaseFirestore db   = FirebaseFirestore.getInstance();
    private final FirebaseAuth      auth = FirebaseAuth.getInstance();

    // Static — survive fragment/ViewModel recreation
    private static MutableLiveData<List<SavingGoal>> allGoalsLd       = null;
    private static MutableLiveData<List<SavingGoal>> recentGoalsLd    = null;
    private static MutableLiveData<List<SavingGoal>> completedGoalsLd = null;
    private static ListenerRegistration               masterReg        = null;

    private String uid() {
        return auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : "";
    }

    private com.google.firebase.firestore.CollectionReference col() {
        return db.collection("users").document(uid()).collection(COL);
    }

    /**
     * One master listener on the whole collection — no compound query, no index needed.
     * Filters and sorts in memory, then pushes to all three LiveData instances.
     */
    private void ensureMasterListener() {
        if (masterReg != null) return;

        if (allGoalsLd    == null) allGoalsLd    = new MutableLiveData<>();
        if (recentGoalsLd == null) recentGoalsLd = new MutableLiveData<>();
        if (completedGoalsLd == null) completedGoalsLd = new MutableLiveData<>();

        masterReg = col().addSnapshotListener((snap, e) -> {
            if (snap == null) return;

            List<SavingGoal> all       = new ArrayList<>();
            List<SavingGoal> active    = new ArrayList<>();
            List<SavingGoal> completed = new ArrayList<>();

            for (var doc : snap.getDocuments()) {
                SavingGoal g = SavingGoal.fromMap(doc.getId(), doc.getData());
                all.add(g);
                if (g.isCompleted()) completed.add(g);
                else                 active.add(g);
            }

            // Sort active by deadline ascending
            Collections.sort(active, (a, b) -> Long.compare(a.getDeadline(), b.getDeadline()));
            // Sort completed by completedDate descending
            Collections.sort(completed, (a, b) -> Long.compare(b.getCompletedDate(), a.getCompletedDate()));

            allGoalsLd.postValue(active);
            recentGoalsLd.postValue(active.size() > 3 ? active.subList(0, 3) : active);
            completedGoalsLd.postValue(completed);
        });
    }

    // ── Write operations ──────────────────────────────────────────────────────

    public void insert(SavingGoal g) {
        String docId = g.getFirestoreId() != null ? g.getFirestoreId()
                : String.valueOf(System.currentTimeMillis());
        g.setFirestoreId(docId);
        col().document(docId).set(g.toMap());
    }

    public void update(SavingGoal g) {
        if (g.getFirestoreId() == null) { insert(g); return; }
        col().document(g.getFirestoreId()).set(g.toMap());
    }

    public void updateSync(SavingGoal g) { update(g); }

    public void delete(SavingGoal g) {
        if (g.getFirestoreId() != null) col().document(g.getFirestoreId()).delete();
    }

    public void deleteSync(SavingGoal g) { delete(g); }

    public void deleteAll() {
        col().get().addOnSuccessListener(snap -> {
            for (var doc : snap.getDocuments()) doc.getReference().delete();
        });
    }

    // ── Read operations ───────────────────────────────────────────────────────

    public LiveData<List<SavingGoal>> getAllGoals() {
        ensureMasterListener();
        return allGoalsLd;
    }

    public LiveData<List<SavingGoal>> getRecentGoals() {
        ensureMasterListener();
        return recentGoalsLd;
    }

    public LiveData<List<SavingGoal>> getCompletedGoals() {
        ensureMasterListener();
        return completedGoalsLd;
    }

    /** Call on logout to reset static state for next user. */
    public static void reset() {
        if (masterReg != null) { masterReg.remove(); masterReg = null; }
        allGoalsLd       = null;
        recentGoalsLd    = null;
        completedGoalsLd = null;
    }

    public int getCompletedCountQualifyingSync() {
        try {
            CountDownLatch latch = new CountDownLatch(1);
            int[] count = {0};
            col().get().addOnSuccessListener(snap -> {
                for (var doc : snap.getDocuments()) {
                    Boolean completed     = doc.getBoolean("completed");
                    Double  target        = doc.getDouble("targetAmount");
                    Long    completedDate = doc.getLong("completedDate");
                    Long    deadline      = doc.getLong("deadline");
                    if (Boolean.TRUE.equals(completed)
                            && target != null && target >= 1000
                            && completedDate != null && deadline != null
                            && completedDate <= deadline) {
                        count[0]++;
                    }
                }
                latch.countDown();
            }).addOnFailureListener(e2 -> latch.countDown());
            latch.await(5, java.util.concurrent.TimeUnit.SECONDS);
            return count[0];
        } catch (InterruptedException e) {
            return 0;
        }
    }
}