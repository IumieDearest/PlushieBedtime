package com.example.plushiebedtime;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;

/**
 * DAY DETAILS SCREEN (opens when you tap a day on the calendar)
 * Shows, for one date:
 *   - which plushie slept with me (or will) that night
 *   - which hobbies I did
 *   - my note
 * Arrows step to the day before / after. The button opens the hobby log for this date.
 */
public class DayActivity extends AppCompatActivity {

    // The same six hobbies, in the same order, as HobbyLogActivity
    private static final String[] IDS = {"game", "draw", "paint", "read", "write", "other"};
    private static final String[] LABELS = {"Played my game", "Drew", "Painted", "Read", "Wrote", "Something else"};
    private static final int[] ICONS = {
            R.drawable.ic_game, R.drawable.ic_pencil, R.drawable.ic_palette,
            R.drawable.ic_book, R.drawable.ic_notebook, R.drawable.ic_plus};
    private static final int[] TILE_COLORS = {
            R.color.soft_pink, R.color.soft_sky, R.color.soft_butter,
            R.color.soft_mint, R.color.soft_lilac, R.color.tint};

    // The date being shown (month is 1-12)
    private int year;
    private int month;
    private int day;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_day);

        // The date the calendar sent us (or today, just in case)
        Calendar now = Calendar.getInstance();
        year = getIntent().getIntExtra("year", now.get(Calendar.YEAR));
        month = getIntent().getIntExtra("month", now.get(Calendar.MONTH) + 1);
        day = getIntent().getIntExtra("day", now.get(Calendar.DAY_OF_MONTH));

        findViewById(R.id.buttonBack).setOnClickListener(v -> finish());
        findViewById(R.id.buttonPrevDay).setOnClickListener(v -> moveDays(-1));
        findViewById(R.id.buttonNextDay).setOnClickListener(v -> moveDays(1));

        // Open the hobby log for THIS date
        findViewById(R.id.buttonEditHobbies).setOnClickListener(v -> {
            Intent intent = new Intent(this, HobbyLogActivity.class);
            intent.putExtra("year", year);
            intent.putExtra("month", month);
            intent.putExtra("day", day);
            startActivity(intent);
        });
    }

    /** onResume also runs after coming back from the hobby log, so changes show right away. */
    @Override
    protected void onResume() {
        super.onResume();
        drawDay();
    }

    /** Steps forward or back by some days. Calendar handles month and year changes for us. */
    private void moveDays(int amount) {
        Calendar date = Calendar.getInstance();
        date.set(year, month - 1, day);
        date.add(Calendar.DAY_OF_MONTH, amount);
        year = date.get(Calendar.YEAR);
        month = date.get(Calendar.MONTH) + 1;
        day = date.get(Calendar.DAY_OF_MONTH);
        drawDay();
    }

    /** Fills in everything on the screen for the current date. */
    private void drawDay() {
        // ---- Title: "Sunday" / "November 29, 2026" ----
        Calendar date = Calendar.getInstance();
        date.set(year, month - 1, day);
        TextView textWeekday = findViewById(R.id.textWeekday);
        TextView textDate = findViewById(R.id.textDate);
        textWeekday.setText(new SimpleDateFormat("EEEE", Locale.getDefault()).format(date.getTime()));
        textDate.setText(new SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(date.getTime()));

        // ---- Bedtime buddy card ----
        long dayNum = PlushieStore.dayNumber(year, month, day);
        long today = PlushieStore.todayNumber();
        JSONArray friends = PlushieStore.loadFriends(this);

        TextView labelBuddy = findViewById(R.id.labelBuddy);
        TextView textBuddy = findViewById(R.id.textBuddy);
        ImageView imageBuddy = findViewById(R.id.imageBuddy);
        View buddyCircle = findViewById(R.id.buddyCircle);

        if (friends.length() == 0) {
            labelBuddy.setText("BEDTIME BUDDY");
            textBuddy.setText("No friends yet");
            imageBuddy.setImageDrawable(null);
            buddyCircle.setBackground(PlushieStore.oval(color(R.color.tint)));
        } else {
            JSONObject friend = friends.optJSONObject(
                    PlushieStore.friendIndexForDay(this, dayNum, friends.length()));

            // Wording depends on whether the night is past, tonight, or still coming
            if (dayNum < today) {
                labelBuddy.setText("SLEPT WITH ME");
            } else if (dayNum == today) {
                labelBuddy.setText("TONIGHT IT'S");
            } else {
                labelBuddy.setText("THAT NIGHT IT'S");
            }
            textBuddy.setText(friend.optString("name"));
            PlushieStore.showFace(imageBuddy, friend);
            buddyCircle.setBackground(PlushieStore.oval(PlushieStore.softColor(this, friend.optString("color"))));
        }

        // ---- Hobbies ----
        JSONObject saved = PlushieStore.loadHobbyDay(this, PlushieStore.dateKey(year, month, day));

        // Put the saved hobby ids into a set so we can check "was this one done?"
        HashSet<String> done = new HashSet<>();
        String note = "";
        if (saved != null) {
            JSONArray list = saved.optJSONArray("done");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    done.add(list.optString(i));
                }
            }
            note = saved.optString("note", "");
        }

        LinearLayout hobbyList = findViewById(R.id.hobbyList);
        hobbyList.removeAllViews();
        for (int i = 0; i < IDS.length; i++) {
            if (done.contains(IDS[i])) {
                hobbyList.addView(hobbyRow(i));
            }
        }
        findViewById(R.id.textNoHobbies).setVisibility(done.isEmpty() ? View.VISIBLE : View.GONE);

        // ---- Note (the whole card hides when there's no note) ----
        View noteCard = findViewById(R.id.noteCard);
        if (note.isEmpty()) {
            noteCard.setVisibility(View.GONE);
        } else {
            noteCard.setVisibility(View.VISIBLE);
            TextView textNote = findViewById(R.id.textNote);
            textNote.setText(note);
        }

        // ---- Button wording ----
        TextView buttonEditHobbies = findViewById(R.id.buttonEditHobbies);
        buttonEditHobbies.setText(saved == null ? "Log hobbies for this day" : "Edit hobbies");
    }

    /** One hobby line: icon in a soft colored square + its name. */
    private LinearLayout hobbyRow(int i) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(this);
        icon.setImageResource(ICONS[i]);
        icon.setPadding(dp(8), dp(8), dp(8), dp(8));
        icon.setBackground(PlushieStore.roundedBox(color(TILE_COLORS[i]), dp(12), 0, 0));
        row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

        TextView label = new TextView(this);
        label.setText(LABELS[i]);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        label.setTextColor(color(R.color.ink));
        label.setTypeface(label.getTypeface(), Typeface.BOLD);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        labelParams.setMarginStart(dp(12));
        row.addView(label, labelParams);

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(10);
        row.setLayoutParams(rowParams);
        return row;
    }

    private int dp(int value) {
        return PlushieStore.dp(this, value);
    }

    private int color(int colorRes) {
        return ContextCompat.getColor(this, colorRes);
    }
}