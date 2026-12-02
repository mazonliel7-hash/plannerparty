
package com.example.liel;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import com.example.liel.databinding.ActivityPartyBinding;

public class PartyActivity extends BaseActivity {

    private ActivityPartyBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPartyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        String name = getIntent().getStringExtra("partyName");
        String date = getIntent().getStringExtra("partyDate");
        String location = getIntent().getStringExtra("partyLocation");

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(binding.partyOverviewContainer.getId(),
                            PartyOverviewFragment.newInstance(name, date, location))
                    .commit();
        }

        binding.backButton.setOnClickListener(v -> finish());

        binding.guestsTasksButton.setOnClickListener(v -> {

            Intent intent = new Intent(
                    PartyActivity.this,
                    GuestsTasksActivity.class
            );

            intent.putExtra(
                    "partyId",
                    getIntent().getStringExtra("partyId")
            );

            intent.putExtra(
                    "partyName",
                    getIntent().getStringExtra("partyName")
            );

            startActivity(intent);
        });

        // מעבר למסך ניהול התקציב
        binding.budgetButton.setOnClickListener(v -> {

            Intent intent = new Intent(
                    PartyActivity.this,
                    BudgetActivity.class
            );

            intent.putExtra(
                    "partyId",
                    getIntent().getStringExtra("partyId")
            );

            startActivity(intent);
        });

        binding.aiButton.setOnClickListener(v ->
                startActivity(new Intent(this, AssistantActivity.class)));
    }
}
