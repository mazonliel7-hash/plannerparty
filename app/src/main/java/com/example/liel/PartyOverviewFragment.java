
package com.example.liel;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class PartyOverviewFragment extends Fragment {

    private static final String ARG_NAME = "name";
    private static final String ARG_DATE = "date";
    private static final String ARG_LOCATION = "location";

    public static PartyOverviewFragment newInstance(
            String name, String date, String location) {

        PartyOverviewFragment fragment = new PartyOverviewFragment();

        Bundle args = new Bundle();
        args.putString(ARG_NAME, name);
        args.putString(ARG_DATE, date);
        args.putString(ARG_LOCATION, location);

        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        Bundle args = getArguments();

        String name = args != null ? args.getString(ARG_NAME) : null;
        String date = args != null ? args.getString(ARG_DATE) : null;
        String location = args != null ? args.getString(ARG_LOCATION) : null;

        LinearLayout card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(20), dp(22), dp(20));
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dp(22));
        background.setStroke(dp(1), Color.rgb(255, 210, 225));
        card.setBackground(background);
        card.setElevation(dp(5));

        TextView title = new TextView(requireContext());
        title.setText("פרטי המסיבה 💗");
        title.setTextSize(23);
        title.setTextColor(Color.rgb(185, 45, 104));
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        addDetail(card, "שם המסיבה", name);
        addDetail(card, "תאריך המסיבה", date);
        addDetail(card, "מיקום המסיבה", location);

        return card;
    }

    private void addDetail(LinearLayout parent, String label, String value) {

        TextView text = new TextView(requireContext());

        String displayValue =
                value == null || value.trim().isEmpty()
                        ? "לא הוזן"
                        : value;

        text.setText(label + "\n" + displayValue);
        text.setTextSize(17);
        text.setTextColor(Color.rgb(90, 65, 78));
        text.setPadding(0, dp(15), 0, dp(5));
        text.setGravity(Gravity.RIGHT);

        parent.addView(text);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
