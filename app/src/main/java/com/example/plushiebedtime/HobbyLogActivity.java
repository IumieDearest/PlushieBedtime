package com.example.plushiebedtime;

import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;

/**
 * "WHAT HOBBIES HAVE YA DONE?" SCREEN
 * Pick a date, tap the hobbies you did, add an optional note, save.
 * Opening a day that already has hobbies loads them, so you can edit them.
 */
public class HobbyLogActivity extends AppCompatActivity {

    // The six hobby tiles. Same position in each array = same tile.
    private static final String[] IDS = {"game", "draw", "paint", "read", "write", "other"};
    private static final String[] LABELS = {"Played my game", "Drew", "Painted", "Read", "Wrote", "Something else"};
    private static final int[] ICONS = {
            R.drawable.ic_game, R.drawable.ic_pencil, R.drawable.ic_palette,
            R.drawable.ic_book, R.drawable.ic_notebook, R.drawable.ic_plus};
    private static final int[] TILE_COLORS = {
            R.color.soft_pink, R.color.soft_sky, R.color.soft_butter,
            R.color.soft_mint, R.color.soft_lilac, R.color.card};

    // The date being logged (month is 1-12)
    private int year;
    private int month;
    private int day;

    // Which hobby ids are ticked right now
    private final HashSet<String> chosen = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_hobby_log);

        // Use the date the home screen sent us, or today if none was sent
        Calendar now = Calendar.getInstance();
        year = getIntent().getIntExtra("year", now.get(Calendar.YEAR));
        month = getIntent().getIntExtra("month", now.get(Calendar.MONTH) + 1);
        day = getIntent().getIntExtra("day", now.get(Calendar.DAY_OF_MONTH));

        findViewById(R.id.buttonBack).setOnClickListener(v -> finish());

        // Date pill -> calendar picker
        findViewById(R.id.buttonDate).setOnClickListener(v ->
                new DatePickerDialog(this, (picker, pickedYear, pickedMonth, pickedDay) -> {
                    year = pickedYear;
                    month = pickedMonth + 1;   // the picker counts months from 0
                    day = pickedDay;
                    loadDay();
                }, year, month - 1, day).show());

        findViewById(R.id.buttonSave).setOnClickListener(v -> save());

        loadDay();
    }

    /** Shows the date and loads anything already saved for it. */
    private void loadDay() {
        Calendar date = Calendar.getInstance();
        date.set(year, month - 1, day);
        TextView buttonDate = findViewById(R.id.buttonDate);
        buttonDate.setText(new SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(date.getTime()));

        chosen.clear();
        EditText editNote = findViewById(R.id.editNote);
        editNote.setText("");

        JSONObject saved = PlushieStore.loadHobbyDay(this, PlushieStore.dateKey(year, month, day));
        if (saved != null) {
            JSONArray done = saved.optJSONArray("done");
            if (done != null) {
                for (int i = 0; i < done.length(); i++) {
                    chosen.add(done.optString(i));
                }
            }
            editNote.setText(saved.optString("note", ""));
        }

        drawTiles();
    }

    /** Builds the 2-column grid of hobby tiles. Ticked tiles get a purple ring and a check. */
    private void drawTiles() {
        GridLayout grid = findViewById(R.id.hobbyGrid);
        grid.removeAllViews();

        int accent = color(R.color.accent);

        for (int i = 0; i < IDS.length; i++) {
            final String id = IDS[i];
            boolean on = chosen.contains(id);

            // The tile itself
            FrameLayout tile = new FrameLayout(this);
            tile.setBackground(PlushieStore.roundedBox(color(TILE_COLORS[i]), dp(22), dp(3),
                    on ? accent : Color.TRANSPARENT));
            tile.setPadding(dp(14), dp(12), dp(14), dp(12));
            tile.setContentDescription(LABELS[i] + (on ? ", selected" : ""));

            // Icon in a small rounded square (top left)
            ImageView icon = new ImageView(this);
            icon.setImageResource(ICONS[i]);
            icon.setPadding(dp(8), dp(8), dp(8), dp(8));
            icon.setBackground(PlushieStore.roundedBox(color(R.color.icon_tile), dp(14), 0, 0));
            tile.addView(icon, new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP | Gravity.START));

            // Label (bottom left)
            TextView label = new TextView(this);
            label.setText(LABELS[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            label.setTextColor(color(R.color.ink));
            label.setTypeface(label.getTypeface(), Typeface.BOLD);
            tile.addView(label, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.START));

            // Check badge (top right), only when ticked
            if (on) {
                ImageView check = new ImageView(this);
                check.setImageResource(R.drawable.ic_check);
                ImageViewCompat.setImageTintList(check, ColorStateList.valueOf(color(R.color.on_accent)));
                check.setBackground(PlushieStore.oval(accent));
                check.setPadding(dp(6), dp(6), dp(6), dp(6));
                tile.addView(check, new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP | Gravity.END));
            }

            // Tap = tick / untick, then redraw
            tile.setOnClickListener(v -> {
                if (chosen.contains(id)) {
                    chosen.remove(id);
                } else {
                    chosen.add(id);
                }
                drawTiles();
            });

            // Two equal columns
            GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f));
            params.width = 0;
            params.height = dp(96);
            params.setMargins(dp(6), dp(6), dp(6), dp(6));
            grid.addView(tile, params);
        }

        // "Add to my day (2)"
        TextView buttonSave = findViewById(R.id.buttonSave);
        buttonSave.setText("Add to my day (" + chosen.size() + ")");
    }

    /** Saves the ticked hobbies + note for this date, then goes back home. */
    private void save() {
        JSONArray done = new JSONArray();
        for (String id : IDS) {          // loop over IDS so they're saved in a tidy order
            if (chosen.contains(id)) {
                done.put(id);
            }
        }
        EditText editNote = findViewById(R.id.editNote);
        PlushieStore.saveHobbyDay(this, PlushieStore.dateKey(year, month, day), done, editNote.getText().toString());

        Toast.makeText(this, "Saved to your day!", Toast.LENGTH_SHORT).show();
        finish();
    }

    private int dp(int value) {
        return PlushieStore.dp(this, value);
    }

    private int color(int colorRes) {
        return ContextCompat.getColor(this, colorRes);
    }
}