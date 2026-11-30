package com.example.plushiebedtime;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * HOME SCREEN
 *  - "Tonight it's ___!" card (+ who's next tomorrow)
 *  - Month calendar: each night shows whose turn it is, and a dot if I logged a hobby
 *    (tap a day to see its details)
 *  - Paw button: opens "My plushies" to edit, delete or reorder friends
 *  - Moon/sun button for black mode
 *  - The + button (lower left) opens a small menu: hobbies or a new friend
 */
public class MainActivity extends AppCompatActivity {

    // Which month the calendar is showing right now (month is 1-12)
    private int shownYear;
    private int shownMonth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Apply the saved black mode setting BEFORE the screen is built
        AppCompatDelegate.setDefaultNightMode(PlushieStore.isDark(this)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Start the calendar on the current month
        Calendar now = Calendar.getInstance();
        shownYear = now.get(Calendar.YEAR);
        shownMonth = now.get(Calendar.MONTH) + 1;

        // "Sunday, November 29"
        TextView textDate = findViewById(R.id.textDate);
        textDate.setText(new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now.getTime()));

        // ---- Moon / sun button: switches black mode on and off ----
        ImageButton buttonTheme = findViewById(R.id.buttonTheme);
        buttonTheme.setImageResource(PlushieStore.isDark(this) ? R.drawable.ic_sun : R.drawable.ic_moon);
        buttonTheme.setOnClickListener(v -> {
            boolean dark = !PlushieStore.isDark(this);   // flip it
            PlushieStore.setDark(this, dark);            // remember it
            // Android rebuilds the screen using values-night/colors.xml (or values/colors.xml)
            AppCompatDelegate.setDefaultNightMode(dark
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO);
        });

        // ---- Paw button: opens "My plushies" (edit, delete, reorder) ----
        findViewById(R.id.buttonFriends).setOnClickListener(v ->
                startActivity(new Intent(this, FriendsActivity.class)));

        // ---- Previous / next month arrows ----
        findViewById(R.id.buttonPrevMonth).setOnClickListener(v -> {
            shownMonth--;
            if (shownMonth < 1) {       // went before January -> December of last year
                shownMonth = 12;
                shownYear--;
            }
            drawCalendar();
        });
        findViewById(R.id.buttonNextMonth).setOnClickListener(v -> {
            shownMonth++;
            if (shownMonth > 12) {      // went past December -> January of next year
                shownMonth = 1;
                shownYear++;
            }
            drawCalendar();
        });

        // ---- The + menu ----
        View addMenu = findViewById(R.id.addMenu);
        ImageButton buttonAdd = findViewById(R.id.buttonAdd);

        // + toggles the menu open/closed
        buttonAdd.setOnClickListener(v -> setMenuOpen(addMenu.getVisibility() != View.VISIBLE));
        // Tapping the dark background also closes it
        addMenu.setOnClickListener(v -> setMenuOpen(false));

        findViewById(R.id.cardHobby).setOnClickListener(v -> {
            setMenuOpen(false);
            startActivity(new Intent(this, HobbyLogActivity.class));   // opens on today
        });
        findViewById(R.id.cardFriend).setOnClickListener(v -> {
            setMenuOpen(false);
            startActivity(new Intent(this, NewFriendActivity.class));
        });
    }

    /**
     * onResume runs every time we come BACK to this screen too,
     * e.g. after adding a friend or saving hobbies, so everything stays up to date.
     */
    @Override
    protected void onResume() {
        super.onResume();
        drawTonight();
        drawCalendar();
        drawLegend();
    }

    /** Shows or hides the + menu, and swaps the button between + and x. */
    private void setMenuOpen(boolean open) {
        View addMenu = findViewById(R.id.addMenu);
        ImageButton buttonAdd = findViewById(R.id.buttonAdd);

        addMenu.setVisibility(open ? View.VISIBLE : View.GONE);

        if (open) {
            buttonAdd.setImageResource(R.drawable.ic_close);
            buttonAdd.setBackgroundResource(R.drawable.bg_circle_card);
            ImageViewCompat.setImageTintList(buttonAdd, ColorStateList.valueOf(color(R.color.accent)));
        } else {
            buttonAdd.setImageResource(R.drawable.ic_plus);
            buttonAdd.setBackgroundResource(R.drawable.bg_circle_accent);
            ImageViewCompat.setImageTintList(buttonAdd, ColorStateList.valueOf(color(R.color.on_accent)));
        }
    }

    /** Fills in the "Tonight it's ___!" card. */
    private void drawTonight() {
        JSONArray friends = PlushieStore.loadFriends(this);

        TextView labelTonight = findViewById(R.id.labelTonight);
        TextView textTonight = findViewById(R.id.textTonight);
        ImageView imageTonight = findViewById(R.id.imageTonight);
        View tonightCircle = findViewById(R.id.tonightCircle);
        View rowTomorrow = findViewById(R.id.rowTomorrow);

        // No plushies saved yet: show a friendly hint instead
        if (friends.length() == 0) {
            labelTonight.setText("No friends yet");
            textTonight.setText("Tap +");
            imageTonight.setImageDrawable(null);
            tonightCircle.setBackground(PlushieStore.oval(color(R.color.tint)));
            rowTomorrow.setVisibility(View.GONE);
            return;
        }

        long today = PlushieStore.todayNumber();
        int count = friends.length();
        JSONObject tonight = friends.optJSONObject(PlushieStore.friendIndexForDay(this, today, count));
        JSONObject tomorrow = friends.optJSONObject(PlushieStore.friendIndexForDay(this, today + 1, count));

        labelTonight.setText("TONIGHT IT'S");
        textTonight.setText(tonight.optString("name") + "!");
        PlushieStore.showFace(imageTonight, tonight);
        tonightCircle.setBackground(PlushieStore.oval(PlushieStore.softColor(this, tonight.optString("color"))));

        rowTomorrow.setVisibility(View.VISIBLE);
        ImageView imageTomorrow = findViewById(R.id.imageTomorrow);
        TextView textTomorrow = findViewById(R.id.textTomorrow);
        PlushieStore.showFace(imageTomorrow, tomorrow);
        textTomorrow.setText(tomorrow.optString("name"));
    }

    /**
     * Builds the calendar grid for shownYear / shownMonth.
     * Each day cell = the day number, whose face it is, and a dot if a hobby was logged.
     */
    private void drawCalendar() {
        // "November 2026"
        Calendar first = Calendar.getInstance();
        first.clear();
        first.set(shownYear, shownMonth - 1, 1);
        TextView textMonth = findViewById(R.id.textMonth);
        textMonth.setText(new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(first.getTime()));

        // How many empty boxes before day 1? (Sunday = 1, so a Sunday start needs 0)
        int blanks = first.get(Calendar.DAY_OF_WEEK) - 1;
        int daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH);

        JSONArray friends = PlushieStore.loadFriends(this);
        JSONObject hobbies = PlushieStore.loadHobbies(this);
        long today = PlushieStore.todayNumber();

        GridLayout grid = findViewById(R.id.calendarGrid);
        grid.removeAllViews();   // clear the old month first

        for (int i = 0; i < blanks + daysInMonth; i++) {
            // Every box (blank or not) takes one equal-width column
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f));
            params.width = 0;
            params.height = dp(52);
            params.setMargins(dp(2), dp(3), dp(2), dp(3));
            grid.addView(cell, params);

            if (i < blanks) {
                continue;   // empty box before the 1st
            }

            int day = i - blanks + 1;
            long dayNum = PlushieStore.dayNumber(shownYear, shownMonth, day);
            String key = PlushieStore.dateKey(shownYear, shownMonth, day);

            // Background: today = purple ring, past days = slightly darker, future = card color
            if (dayNum == today) {
                cell.setBackground(PlushieStore.roundedBox(color(R.color.tint), dp(14), dp(2), color(R.color.accent)));
            } else if (dayNum < today) {
                cell.setBackground(PlushieStore.roundedBox(color(R.color.past), dp(14), 0, 0));
            } else {
                cell.setBackground(PlushieStore.roundedBox(color(R.color.card), dp(14), 0, 0));
            }

            // Day number
            TextView number = new TextView(this);
            number.setText(String.valueOf(day));
            number.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            number.setTextColor(color(R.color.ink));
            number.setTypeface(number.getTypeface(), android.graphics.Typeface.BOLD);
            cell.addView(number);

            // Whose turn it is that night
            ImageView face = new ImageView(this);
            if (friends.length() > 0) {
                int index = PlushieStore.friendIndexForDay(this, dayNum, friends.length());
                PlushieStore.showFace(face, friends.optJSONObject(index));
            }
            cell.addView(face, new LinearLayout.LayoutParams(dp(24), dp(24)));

            // Hobby dot (invisible when nothing was logged)
            View dot = new View(this);
            dot.setBackground(PlushieStore.oval(hobbies.has(key) ? color(R.color.accent) : Color.TRANSPARENT));
            LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(5), dp(5));
            dotParams.topMargin = dp(1);
            cell.addView(dot, dotParams);

            // Tap a day -> open the details page for that date
            final int tappedDay = day;
            cell.setOnClickListener(v -> {
                Intent intent = new Intent(this, DayActivity.class);
                intent.putExtra("year", shownYear);
                intent.putExtra("month", shownMonth);
                intent.putExtra("day", tappedDay);
                startActivity(intent);
            });
        }
    }

    /** The little "● Mochi ● Pip ● Biscuit ● hobby" row under the calendar. */
    private void drawLegend() {
        LinearLayout legend = findViewById(R.id.legend);
        legend.removeAllViews();

        JSONArray friends = PlushieStore.loadFriends(this);
        for (int i = 0; i < friends.length(); i++) {
            JSONObject friend = friends.optJSONObject(i);
            legend.addView(legendItem(friend.optString("name"), Color.parseColor(friend.optString("color")), 10));
        }
        legend.addView(legendItem("hobby", color(R.color.accent), 6));
    }

    /** One legend entry: a colored dot followed by a word. */
    private TextView legendItem(String text, int dotColor, int dotSizeDp) {
        GradientDrawable dot = PlushieStore.oval(dotColor);
        dot.setSize(dp(dotSizeDp), dp(dotSizeDp));

        TextView item = new TextView(this);
        item.setText(text);
        item.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        item.setTextColor(color(R.color.muted));
        item.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
        item.setCompoundDrawablePadding(dp(4));
        item.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMarginStart(dp(14));
        item.setLayoutParams(params);
        return item;
    }

    // Short helpers so the code above stays readable
    private int dp(int value) {
        return PlushieStore.dp(this, value);
    }

    private int color(int colorRes) {
        return ContextCompat.getColor(this, colorRes);
    }
}