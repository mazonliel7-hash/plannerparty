package com.example.liel;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.liel.databinding.ActivityHomeBinding;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

public class HomeActivity extends BaseActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private ActivityHomeBinding binding;
    private PartyAdapter partyAdapter;
    private TextView emptyPartiesText;

    private ListenerRegistration partiesListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // בקשת הרשאה להתראות באנדרואיד 13 ומעלה
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {

                requestPermissions(
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        101
                );
            }
        }

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        emptyPartiesText = binding.emptyPartiesText;
        partyAdapter = new PartyAdapter(
                this::openParty,
                this::confirmDeleteParty
        );
        binding.partiesList.setLayoutManager(new LinearLayoutManager(this));
        binding.partiesList.setAdapter(partyAdapter);

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        // כפתור יצירת מסיבה
        binding.createPartyButton.setOnClickListener(v -> showCreatePartyDialog());

        // פתיחת העוזרת החכמה
        binding.assistantButton.setOnClickListener(v -> {
                    Intent intent = new Intent(
                            HomeActivity.this,
                            AssistantActivity.class
                    );
                    startActivity(intent);
                });

        loadParties(user.getUid());
    }

    // יצירת מסיבה חדשה
    private void showCreatePartyDialog() {

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 10, 40, 10);
        form.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        EditText partyNameInput = new EditText(this);
        partyNameInput.setHint("שם המסיבה");

        EditText dateInput = new EditText(this);
        dateInput.setHint("תאריך המסיבה");
        dateInput.setFocusable(false);
        dateInput.setClickable(true);

        EditText locationInput = new EditText(this);
        locationInput.setHint("מיקום המסיבה");

        form.addView(partyNameInput);
        form.addView(dateInput);
        form.addView(locationInput);

        dateInput.setOnClickListener(v -> {

            Calendar calendar = Calendar.getInstance();

            DatePickerDialog datePicker = new DatePickerDialog(
                    HomeActivity.this,
                    (view, year, month, day) -> {

                        String date = String.format(
                                Locale.getDefault(),
                                "%02d/%02d/%04d",
                                day,
                                month + 1,
                                year
                        );

                        dateInput.setText(date);
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
            );

            datePicker.show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("🎉 יצירת מסיבה חדשה")
                .setView(form)
                .setPositiveButton("שמירה", null)
                .setNegativeButton("ביטול", null)
                .create();

        dialog.setOnShowListener(d -> {

            Button saveButton =
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            saveButton.setOnClickListener(v -> {

                String partyName =
                        partyNameInput.getText().toString().trim();

                String partyDate =
                        dateInput.getText().toString().trim();

                String partyLocation =
                        locationInput.getText().toString().trim();

                if (partyName.isEmpty() || partyDate.isEmpty()) {
                    Toast.makeText(
                            HomeActivity.this,
                            "נא למלא שם ותאריך למסיבה",
                            Toast.LENGTH_SHORT
                    ).show();
                    return;
                }

                FirebaseUser user = auth.getCurrentUser();

                if (user == null) {
                    Toast.makeText(
                            HomeActivity.this,
                            "יש להתחבר מחדש",
                            Toast.LENGTH_SHORT
                    ).show();
                    return;
                }

                Map<String, Object> party = new HashMap<>();
                party.put("name", partyName);
                party.put("date", partyDate);
                party.put("location", partyLocation);
                party.put("ownerId", user.getUid());
                party.put("createdAt", FieldValue.serverTimestamp());

                db.collection("users")
                        .document(user.getUid())
                        .collection("parties")
                        .add(party)
                        .addOnSuccessListener(documentReference -> {

                            // תזמון תזכורת ליום לפני המסיבה
                            PartyReminder.schedule(
                                    HomeActivity.this,
                                    documentReference.getId(),
                                    partyName,
                                    partyDate
                            );

                            Toast.makeText(
                                    HomeActivity.this,
                                    "המסיבה נשמרה בהצלחה! 💗",
                                    Toast.LENGTH_SHORT
                            ).show();

                            dialog.dismiss();
                        })
                        .addOnFailureListener(e -> {

                            Toast.makeText(
                                    HomeActivity.this,
                                    "שמירת המסיבה נכשלה: "
                                            + e.getLocalizedMessage(),
                                    Toast.LENGTH_LONG
                            ).show();
                        });
            });
        });

        dialog.show();
    }

    // טעינת המסיבות וחלוקה למסיבות קרובות ולעבר
    private void loadParties(String userId) {

        partiesListener = db.collection("users")
                .document(userId)
                .collection("parties")
                .addSnapshotListener((snapshots, error) -> {

                    if (error != null) {
                        Toast.makeText(
                                HomeActivity.this,
                                "לא ניתן לטעון מסיבות",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    if (snapshots == null) {
                        return;
                    }

                    if (snapshots.isEmpty()) {
                        emptyPartiesText.setVisibility(View.VISIBLE);
                        partyAdapter.setRows(Collections.emptyList());
                        return;
                    }

                    emptyPartiesText.setVisibility(View.GONE);

                    List<DocumentSnapshot> upcomingParties =
                            new ArrayList<>();

                    List<DocumentSnapshot> pastParties =
                            new ArrayList<>();

                    Date today = getToday();

                    for (DocumentSnapshot document :
                            snapshots.getDocuments()) {

                        String dateString = document.getString("date");
                        Date partyDate = parseDate(dateString);

                        if (partyDate == null ||
                                !partyDate.before(today)) {

                            upcomingParties.add(document);

                        } else {

                            pastParties.add(document);
                        }
                    }

                    // מסיבות קרובות: מהקרובה ביותר לרחוקה ביותר
                    Collections.sort(
                            upcomingParties,
                            (a, b) -> compareDates(a, b, false)
                    );

                    // מסיבות שעברו: מהאחרונה לישנה ביותר
                    Collections.sort(
                            pastParties,
                            (a, b) -> compareDates(a, b, true)
                    );

                    List<PartyRow> rows = new ArrayList<>();
                    if (!upcomingParties.isEmpty()) {
                        rows.add(PartyRow.header("🎉 המסיבות הקרובות"));
                        for (DocumentSnapshot document : upcomingParties) {
                            rows.add(PartyRow.party(document));
                        }
                    }
                    if (!pastParties.isEmpty()) {
                        rows.add(PartyRow.header("📁 מסיבות שעברו"));
                        for (DocumentSnapshot document : pastParties) {
                            rows.add(PartyRow.party(document));
                        }
                    }
                    partyAdapter.setRows(rows);
                });
    }

    // קבלת התאריך של היום ללא שעה
    private Date getToday() {

        Calendar calendar = Calendar.getInstance();

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        return calendar.getTime();
    }

    // המרת תאריך מהפורמט שנשמר ב-Firebase
    private Date parseDate(String dateString) {

        if (dateString == null || dateString.isEmpty()) {
            return null;
        }

        SimpleDateFormat format =
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

        format.setLenient(false);

        try {
            return format.parse(dateString);
        } catch (ParseException e) {
            return null;
        }
    }

    // השוואת תאריכים לצורך מיון
    private int compareDates(
            DocumentSnapshot first,
            DocumentSnapshot second,
            boolean reverse) {

        Date firstDate = parseDate(first.getString("date"));
        Date secondDate = parseDate(second.getString("date"));

        if (firstDate == null && secondDate == null) {
            return 0;
        }

        if (firstDate == null) {
            return 1;
        }

        if (secondDate == null) {
            return -1;
        }

        return reverse
                ? secondDate.compareTo(firstDate)
                : firstDate.compareTo(secondDate);
    }

    private void openParty(DocumentSnapshot document) {
        Intent intent = new Intent(this, PartyActivity.class);
        intent.putExtra("partyId", document.getId());
        intent.putExtra("partyName", document.getString("name"));
        intent.putExtra("partyDate", document.getString("date"));
        intent.putExtra("partyLocation", document.getString("location"));
        startActivity(intent);
    }

    private static final class PartyRow {
        final String title;
        final DocumentSnapshot party;
        private PartyRow(String title, DocumentSnapshot party) { this.title = title; this.party = party; }
        static PartyRow header(String title) { return new PartyRow(title, null); }
        static PartyRow party(DocumentSnapshot party) { return new PartyRow(null, party); }
    }

    private final class PartyAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_HEADER = 0;
        private static final int TYPE_PARTY = 1;
        private final List<PartyRow> rows = new ArrayList<>();
        private final PartyClickListener partyClickListener;
        private final PartyClickListener deleteClickListener;

        PartyAdapter(PartyClickListener partyClickListener, PartyClickListener deleteClickListener) {
            this.partyClickListener = partyClickListener;
            this.deleteClickListener = deleteClickListener;
        }
        void setRows(List<PartyRow> newRows) {
            rows.clear(); rows.addAll(newRows); notifyDataSetChanged();
        }
        @Override public int getItemViewType(int position) {
            return rows.get(position).party == null ? TYPE_HEADER : TYPE_PARTY;
        }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            if (viewType == TYPE_HEADER) {
                TextView header = new TextView(parent.getContext());
                header.setTextSize(21); header.setTextColor(0xFFB92D68);
                header.setTypeface(null, android.graphics.Typeface.BOLD);
                header.setGravity(Gravity.RIGHT); header.setPadding(5, 30, 5, 15);
                header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                return new HeaderHolder(header);
            }
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            RecyclerView.LayoutParams rowParams = new RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = 20; row.setLayoutParams(rowParams);
            TextView details = new TextView(parent.getContext());
            details.setTextSize(17); details.setTextColor(0xFFB92D68);
            details.setTypeface(null, android.graphics.Typeface.BOLD); details.setGravity(Gravity.RIGHT);
            details.setPadding(30, 25, 30, 25); details.setBackgroundResource(R.drawable.edit_text_background);
            row.addView(details, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView delete = new TextView(parent.getContext());
            delete.setText("מחיקה"); delete.setTextSize(14); delete.setTextColor(0xFFB92D68);
            delete.setGravity(Gravity.CENTER); delete.setPadding(15, 20, 15, 20);
            delete.setBackgroundResource(R.drawable.edit_text_background);
            LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            deleteParams.setMargins(10, 0, 0, 0); row.addView(delete, deleteParams);
            return new PartyHolder(row, details, delete);
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            PartyRow row = rows.get(position);
            if (holder instanceof HeaderHolder) { ((HeaderHolder) holder).title.setText(row.title); return; }
            PartyHolder partyHolder = (PartyHolder) holder;
            DocumentSnapshot document = row.party;
            String name = document.getString("name"), date = document.getString("date"), location = document.getString("location");
            partyHolder.details.setText((name == null ? "מסיבה ללא שם" : name)
                    + "\nתאריך: " + (date == null ? "לא הוגדר תאריך" : date)
                    + "\nמיקום: " + (location == null || location.isEmpty() ? "לא הוגדר מיקום" : location));
            partyHolder.details.setOnClickListener(v -> partyClickListener.onClick(document));
            partyHolder.delete.setOnClickListener(v -> deleteClickListener.onClick(document));
        }
        @Override public int getItemCount() { return rows.size(); }
    }

    private interface PartyClickListener { void onClick(DocumentSnapshot document); }
    private static final class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView title;
        HeaderHolder(TextView title) { super(title); this.title = title; }
    }
    private static final class PartyHolder extends RecyclerView.ViewHolder {
        final TextView details, delete;
        PartyHolder(View itemView, TextView details, TextView delete) {
            super(itemView); this.details = details; this.delete = delete;
        }
    }
    // אישור לפני מחיקת מסיבה וכל הנתונים שלה
    private void confirmDeleteParty(DocumentSnapshot document) {

        String name = document.getString("name");

        if (name == null) {
            name = "המסיבה";
        }

        new AlertDialog.Builder(this)
                .setTitle("מחיקת מסיבה")
                .setMessage(
                        "את בטוחה שברצונך למחוק את \""
                                + name + "\"?\n\n"
                                + "גם רשימת האורחים והמשימות של המסיבה יימחקו."
                )
                .setPositiveButton("כן, למחוק", (dialog, which) -> {

                    FirebaseUser user = auth.getCurrentUser();

                    if (user == null) {
                        Toast.makeText(
                                this,
                                "יש להתחבר מחדש",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    String userId = user.getUid();
                    String partyId = document.getId();

                    // ביטול התזכורת של המסיבה שנמחקת
                    PartyReminder.cancel(this, partyId);

                    // כתובת המסיבה ב-Firebase
                    com.google.firebase.firestore.DocumentReference partyRef =
                            db.collection("users")
                                    .document(userId)
                                    .collection("parties")
                                    .document(partyId);

                    // קודם טוענים את האורחים
                    partyRef.collection("guests")
                            .get()
                            .addOnSuccessListener(guests -> {

                                // לאחר מכן טוענים את המשימות
                                partyRef.collection("tasks")
                                        .get()
                                        .addOnSuccessListener(tasks -> {

                                            List<Task<Void>> deleteTasks =
                                                    new ArrayList<>();

                                            // מחיקת האורחים
                                            for (DocumentSnapshot guest : guests) {
                                                deleteTasks.add(
                                                        guest.getReference().delete()
                                                );
                                            }

                                            // מחיקת המשימות
                                            for (DocumentSnapshot task : tasks) {
                                                deleteTasks.add(
                                                        task.getReference().delete()
                                                );
                                            }

                                            // מחכים שכל המחיקות יסתיימו
                                            Tasks.whenAll(deleteTasks)
                                                    .addOnSuccessListener(unused -> {

                                                        // מחיקת המסיבה עצמה
                                                        partyRef.delete()
                                                                .addOnSuccessListener(result ->
                                                                        Toast.makeText(
                                                                                this,
                                                                                "המסיבה וכל הנתונים שלה נמחקו 💗",
                                                                                Toast.LENGTH_SHORT
                                                                        ).show()
                                                                )
                                                                .addOnFailureListener(e ->
                                                                        showDeleteError()
                                                                );
                                                    })
                                                    .addOnFailureListener(e ->
                                                            showDeleteError()
                                                    );
                                        })
                                        .addOnFailureListener(e ->
                                                showDeleteError()
                                        );
                            })
                            .addOnFailureListener(e ->
                                    showDeleteError()
                            );
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    // הודעת שגיאה במקרה שהמחיקה נכשלה
    private void showDeleteError() {

        Toast.makeText(
                this,
                "לא הצלחנו למחוק את המסיבה. נסי שוב.",
                Toast.LENGTH_LONG
        ).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (partiesListener != null) {
            partiesListener.remove();
        }
    }
}
