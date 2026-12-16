
package com.example.liel;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public class BudgetActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private String userId;
    private String partyId;

    private TextView budgetText, spentText, remainingText;
    private TextView budgetStatusText, emptyExpensesText;
    private TextView categorySummaryText;

    private ProgressBar budgetProgress;
    private LinearLayout expensesContainer;

    private Button setBudgetButton, addExpenseButton, backButton;

    private double budget = 0;
    private double spent = 0;

    private final Map<String, Double> categoryTotals = new TreeMap<>();

    private ListenerRegistration budgetListener;
    private ListenerRegistration expensesListener;

    private final int PINK = Color.parseColor("#E83E82");
    private final int DARK_PINK = Color.parseColor("#B92D68");

    private final String[] categories = {
            "אוכל",
            "שתייה",
            "מוזיקה",
            "עיצוב וקישוטים",
            "מקום",
            "בידור ואטרקציות",
            "אחר"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        db = FirebaseFirestore.getInstance();

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        userId = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        partyId = getIntent().getStringExtra("partyId");

        if (partyId == null || partyId.isEmpty()) {
            Toast.makeText(this, "לא נמצאה מסיבה", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        budgetText = findViewById(R.id.budgetText);
        spentText = findViewById(R.id.spentText);
        remainingText = findViewById(R.id.remainingText);

        budgetStatusText = findViewById(R.id.budgetStatusText);
        emptyExpensesText = findViewById(R.id.emptyExpensesText);
        categorySummaryText = findViewById(R.id.categorySummaryText);

        budgetProgress = findViewById(R.id.budgetProgress);
        expensesContainer = findViewById(R.id.expensesContainer);

        setBudgetButton = findViewById(R.id.setBudgetButton);
        addExpenseButton = findViewById(R.id.addExpenseButton);
        backButton = findViewById(R.id.backButton);

        setBudgetButton.setOnClickListener(v -> showSetBudgetDialog());
        addExpenseButton.setOnClickListener(v -> showAddExpenseDialog());
        backButton.setOnClickListener(v -> finish());

        loadBudget();
        loadExpenses();
    }

    private DocumentReference getPartyReference() {
        return db.collection("users")
                .document(userId)
                .collection("parties")
                .document(partyId);
    }

    private void loadBudget() {
        budgetListener = getPartyReference()
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null) {
                        Toast.makeText(this,
                                "שגיאה בטעינת התקציב",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (snapshot != null && snapshot.exists()) {
                        Double savedBudget = snapshot.getDouble("budget");
                        budget = savedBudget == null ? 0 : savedBudget;
                        updateSummary();
                    }
                });
    }

    private void loadExpenses() {
        expensesListener = getPartyReference()
                .collection("expenses")
                .addSnapshotListener((snapshots, error) -> {

                    if (error != null) {
                        Toast.makeText(this,
                                "שגיאה בטעינת ההוצאות",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    spent = 0;
                    categoryTotals.clear();
                    expensesContainer.removeAllViews();

                    if (snapshots == null || snapshots.isEmpty()) {
                        emptyExpensesText.setVisibility(View.VISIBLE);
                        categorySummaryText.setText("עדיין אין הוצאות");
                        updateSummary();
                        return;
                    }

                    emptyExpensesText.setVisibility(View.GONE);

                    for (DocumentSnapshot document : snapshots.getDocuments()) {

                        String name = document.getString("name");
                        String category = document.getString("category");

                        Double amountValue = document.getDouble("amount");
                        double amount = amountValue == null ? 0 : amountValue;

                        if (name == null) name = "הוצאה";
                        if (category == null) category = "אחר";

                        spent += amount;

                        categoryTotals.put(
                                category,
                                categoryTotals.getOrDefault(category, 0.0) + amount
                        );

                        addExpenseRow(
                                document.getId(),
                                name,
                                category,
                                amount
                        );
                    }

                    updateCategorySummary();
                    updateSummary();
                });
    }

    private void showSetBudgetDialog() {

        EditText input = new EditText(this);
        input.setHint("הכניסי את התקציב בשקלים");
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setTextSize(17);
        input.setPadding(30, 25, 30, 25);

        new AlertDialog.Builder(this)
                .setTitle("הגדרת תקציב 💗")
                .setMessage("מה התקציב הכולל של המסיבה?")
                .setView(input)
                .setPositiveButton("שמירה", (dialog, which) -> {

                    String value = input.getText().toString().trim();

                    if (value.isEmpty()) {
                        Toast.makeText(this,
                                "הכניסי סכום",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    try {
                        double newBudget = Double.parseDouble(value);

                        if (newBudget <= 0 || Double.isInfinite(newBudget)) {
                            Toast.makeText(this,
                                    "התקציב חייב להיות גדול מאפס",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        getPartyReference()
                                .update("budget", newBudget)
                                .addOnSuccessListener(unused ->
                                        Toast.makeText(this,
                                                "התקציב נשמר בהצלחה 💗",
                                                Toast.LENGTH_SHORT).show())
                                .addOnFailureListener(e ->
                                        Toast.makeText(this,
                                                "שגיאה בשמירת התקציב",
                                                Toast.LENGTH_SHORT).show());

                    } catch (NumberFormatException e) {
                        Toast.makeText(this,
                                "הכניסי סכום תקין",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void showAddExpenseDialog() {

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(45, 15, 45, 10);

        EditText nameInput = new EditText(this);
        nameInput.setHint("שם ההוצאה");
        nameInput.setTextSize(16);
        layout.addView(nameInput);

        EditText amountInput = new EditText(this);
        amountInput.setHint("סכום בשקלים");
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setTextSize(16);
        layout.addView(amountInput);

        TextView categoryLabel = new TextView(this);
        categoryLabel.setText("בחרי קטגוריה:");
        categoryLabel.setTextColor(DARK_PINK);
        categoryLabel.setTextSize(16);
        categoryLabel.setPadding(0, 20, 0, 5);
        layout.addView(categoryLabel);

        Spinner categorySpinner = new Spinner(this);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                categories
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        categorySpinner.setAdapter(adapter);
        layout.addView(categorySpinner);

        new AlertDialog.Builder(this)
                .setTitle("הוספת הוצאה 💗")
                .setView(layout)
                .setPositiveButton("הוספה", (dialog, which) -> {

                    String name = nameInput.getText().toString().trim();
                    String amountString = amountInput.getText().toString().trim();
                    String category = categorySpinner.getSelectedItem().toString();

                    if (name.isEmpty() || amountString.isEmpty()) {
                        Toast.makeText(this,
                                "יש למלא שם וסכום",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    try {
                        double amount = Double.parseDouble(amountString);

                        if (amount <= 0 || Double.isInfinite(amount)) {
                            Toast.makeText(this,
                                    "הסכום חייב להיות גדול מאפס",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        Map<String, Object> expense = new HashMap<>();
                        expense.put("name", name);
                        expense.put("amount", amount);
                        expense.put("category", category);
                        expense.put("createdAt", FieldValue.serverTimestamp());

                        getPartyReference()
                                .collection("expenses")
                                .add(expense)
                                .addOnSuccessListener(documentReference ->
                                        Toast.makeText(this,
                                                "ההוצאה נוספה בהצלחה 💗",
                                                Toast.LENGTH_SHORT).show())
                                .addOnFailureListener(e ->
                                        Toast.makeText(this,
                                                "שגיאה בהוספת ההוצאה",
                                                Toast.LENGTH_SHORT).show());

                    } catch (NumberFormatException e) {
                        Toast.makeText(this,
                                "הכניסי סכום תקין",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void updateSummary() {

        budgetText.setText(String.format(
                java.util.Locale.getDefault(),
                "תקציב כולל: %.2f ₪",
                budget
        ));

        spentText.setText(String.format(
                java.util.Locale.getDefault(),
                "סך ההוצאות: %.2f ₪",
                spent
        ));

        double remaining = budget - spent;

        remainingText.setText(String.format(
                java.util.Locale.getDefault(),
                "יתרה: %.2f ₪",
                remaining
        ));

        if (budget <= 0) {
            budgetProgress.setProgress(0);
            budgetStatusText.setText("הגדירי תקציב כדי לעקוב אחרי ההוצאות");
            budgetStatusText.setTextColor(DARK_PINK);
            return;
        }

        int percentage = (int) Math.min(100, (spent / budget) * 100);
        budgetProgress.setProgress(percentage);

        if (spent > budget) {
            budgetStatusText.setText("חרגת מהתקציב! כדאי לבדוק את ההוצאות");
            budgetStatusText.setTextColor(Color.RED);
        } else if (spent >= budget * 0.8) {
            budgetStatusText.setText("שימי לב! ניצלת יותר מ־80% מהתקציב");
            budgetStatusText.setTextColor(DARK_PINK);
        } else {
            budgetStatusText.setText("ניצלת " + percentage + "% מהתקציב 💗");
            budgetStatusText.setTextColor(PINK);
        }
    }

    private void updateCategorySummary() {

        if (categoryTotals.isEmpty()) {
            categorySummaryText.setText("עדיין אין הוצאות");
            return;
        }

        StringBuilder summary = new StringBuilder();

        for (Map.Entry<String, Double> entry : categoryTotals.entrySet()) {

            summary.append("• ")
                    .append(entry.getKey())
                    .append(": ")
                    .append(String.format(
                            java.util.Locale.getDefault(),
                            "%.2f ₪",
                            entry.getValue()
                    ))
                    .append("\n");
        }

        categorySummaryText.setText(summary.toString().trim());
    }

    private void addExpenseRow(
            String documentId,
            String name,
            String category,
            double amount
    ) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(25, 20, 25, 20);
        card.setBackgroundResource(R.drawable.edit_text_background);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(0, 8, 0, 8);
        card.setLayoutParams(cardParams);

        TextView nameText = new TextView(this);
        nameText.setText(name);
        nameText.setTextColor(DARK_PINK);
        nameText.setTextSize(18);
        nameText.setTypeface(null, Typeface.BOLD);

        TextView detailsText = new TextView(this);
        detailsText.setText(
                category + "  •  " +
                        String.format(
                                java.util.Locale.getDefault(),
                                "%.2f ₪",
                                amount
                        )
        );
        detailsText.setTextColor(PINK);
        detailsText.setTextSize(16);
        detailsText.setPadding(0, 8, 0, 8);

        Button deleteButton = new Button(this);
        deleteButton.setText("מחיקת הוצאה");
        deleteButton.setTextColor(Color.WHITE);
        deleteButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(DARK_PINK)
        );

        deleteButton.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("מחיקת הוצאה")
                        .setMessage("למחוק את ההוצאה \"" + name + "\"?")
                        .setPositiveButton("מחיקה", (dialog, which) ->
                                getPartyReference()
                                        .collection("expenses")
                                        .document(documentId)
                                        .delete()
                                        .addOnSuccessListener(unused ->
                                                Toast.makeText(this,
                                                        "ההוצאה נמחקה",
                                                        Toast.LENGTH_SHORT).show())
                                        .addOnFailureListener(e ->
                                                Toast.makeText(this,
                                                        "לא ניתן למחוק את ההוצאה",
                                                        Toast.LENGTH_SHORT).show()))
                        .setNegativeButton("ביטול", null)
                        .show()
        );

        card.addView(nameText);
        card.addView(detailsText);
        card.addView(deleteButton);

        expensesContainer.addView(card);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (budgetListener != null) {
            budgetListener.remove();
        }

        if (expensesListener != null) {
            expensesListener.remove();
        }
    }
}
