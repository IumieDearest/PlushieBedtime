package com.example.plushiebedtime;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * "MY PLUSHIES" SCREEN
 * Shows every friend in bedtime order. Each row has:
 *   ↑ / ↓   move them earlier or later in the line-up
 *   pencil  edit them (opens NewFriendActivity in edit mode)
 *   trash   delete them (asks first)
 *
 * Whoever has TONIGHT keeps tonight after a move or delete;
 * the turns just carry on in the new order from there.
 */
public class FriendsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friends);

        findViewById(R.id.buttonBack).setOnClickListener(v -> finish());
        findViewById(R.id.buttonAddFriend).setOnClickListener(v ->
                startActivity(new Intent(this, NewFriendActivity.class)));
    }

    /** Redraw every time we come back (e.g. after editing or adding a friend). */
    @Override
    protected void onResume() {
        super.onResume();
        drawList();
    }

    /** Builds one row per friend. */
    private void drawList() {
        JSONArray friends = PlushieStore.loadFriends(this);
        int count = friends.length();
        int tonight = PlushieStore.friendIndexForDay(this, PlushieStore.todayNumber(), count);

        // "No friends yet" message only when the list is empty
        findViewById(R.id.textEmpty).setVisibility(count == 0 ? View.VISIBLE : View.GONE);

        LinearLayout list = findViewById(R.id.friendList);
        list.removeAllViews();

        for (int i = 0; i < count; i++) {
            final int index = i;   // lambdas need a "final" copy of the loop number
            JSONObject friend = friends.optJSONObject(i);
            String name = friend.optString("name");

            // The row card
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_card);
            row.setPadding(dp(12), dp(10), dp(6), dp(10));

            // Position number: 1, 2, 3...
            TextView number = new TextView(this);
            number.setText(String.valueOf(i + 1));
            number.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            number.setTextColor(color(R.color.muted));
            number.setTypeface(number.getTypeface(), Typeface.BOLD);
            number.setGravity(Gravity.CENTER);
            row.addView(number, new LinearLayout.LayoutParams(dp(20), LinearLayout.LayoutParams.WRAP_CONTENT));

            // Their face
            ImageView face = new ImageView(this);
            PlushieStore.showFace(face, friend);
            LinearLayout.LayoutParams faceParams = new LinearLayout.LayoutParams(dp(44), dp(44));
            faceParams.setMarginStart(dp(4));
            row.addView(face, faceParams);

            // Name (+ "Tonight's buddy" under it if it's their turn)
            LinearLayout nameBox = new LinearLayout(this);
            nameBox.setOrientation(LinearLayout.VERTICAL);
            TextView textName = new TextView(this);
            textName.setText(name);
            textName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            textName.setTextColor(color(R.color.ink));
            textName.setTypeface(textName.getTypeface(), Typeface.BOLD);
            textName.setSingleLine(true);
            textName.setEllipsize(TextUtils.TruncateAt.END);   // long names end with "..."
            nameBox.addView(textName);
            if (i == tonight) {
                TextView badge = new TextView(this);
                badge.setText("Tonight's buddy");
                badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                badge.setTextColor(color(R.color.accent));
                badge.setTypeface(badge.getTypeface(), Typeface.BOLD);
                nameBox.addView(badge);
            }
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            nameParams.setMarginStart(dp(12));
            row.addView(nameBox, nameParams);

            // Buttons. The up/down arrows are the back arrow turned 90 degrees.
            row.addView(iconButton(R.drawable.ic_chevron_left, 90, "Move " + name + " up",
                    i > 0, v -> move(index, index - 1)));
            row.addView(iconButton(R.drawable.ic_chevron_left, -90, "Move " + name + " down",
                    i < count - 1, v -> move(index, index + 1)));
            row.addView(iconButton(R.drawable.ic_pencil, 0, "Edit " + name,
                    true, v -> {
                        Intent intent = new Intent(this, NewFriendActivity.class);
                        intent.putExtra("editIndex", index);
                        startActivity(intent);
                    }));
            row.addView(iconButton(R.drawable.ic_trash, 0, "Delete " + name,
                    true, v -> confirmDelete(index)));

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = dp(10);
            list.addView(row, rowParams);
        }
    }

    /** A small round icon button. Disabled ones (like ↑ on the first row) fade out. */
    private ImageButton iconButton(int iconRes, float rotation, String description,
                                   boolean enabled, View.OnClickListener onClick) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(iconRes);
        button.setRotation(rotation);
        button.setContentDescription(description);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        button.setPadding(dp(10), dp(10), dp(10), dp(10));

        // The round "ripple" you see when tapping, with no box around it
        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
        button.setBackgroundResource(ripple.resourceId);

        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.25f);
        button.setOnClickListener(onClick);
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        return button;
    }

    /** Swaps a friend with their neighbour. */
    private void move(int from, int to) {
        JSONArray friends = PlushieStore.loadFriends(this);
        int tonight = PlushieStore.friendIndexForDay(this, PlushieStore.todayNumber(), friends.length());

        // Swap the two friends
        JSONObject first = friends.optJSONObject(from);
        JSONObject second = friends.optJSONObject(to);
        try {
            friends.put(from, second);
            friends.put(to, first);
        } catch (JSONException e) {
            return;
        }

        // Follow tonight's buddy to their new spot, so tonight doesn't change
        if (tonight == from) {
            tonight = to;
        } else if (tonight == to) {
            tonight = from;
        }

        PlushieStore.saveFriends(this, friends, tonight);
        drawList();
    }

    /** Asks before deleting, since it can't be undone. */
    private void confirmDelete(int index) {
        String name = PlushieStore.loadFriends(this).optJSONObject(index).optString("name");
        new AlertDialog.Builder(this)
                .setTitle("Say goodbye to " + name + "?")
                .setMessage(name + " will be taken out of the bedtime line-up.")
                .setPositiveButton("Delete", (dialog, which) -> deleteFriend(index))
                .setNegativeButton("Keep", null)
                .show();
    }

    /** Removes a friend and keeps the turns going. */
    private void deleteFriend(int index) {
        JSONArray friends = PlushieStore.loadFriends(this);
        int tonight = PlushieStore.friendIndexForDay(this, PlushieStore.todayNumber(), friends.length());

        friends.remove(index);
        int newCount = friends.length();

        if (newCount == 0) {
            tonight = 0;
        } else if (tonight > index) {
            tonight = tonight - 1;          // everyone after the deleted friend moves up one spot
        } else if (tonight == index) {
            tonight = tonight % newCount;   // they had tonight: the next friend in line takes it
        }

        PlushieStore.saveFriends(this, friends, tonight);
        drawList();
    }

    private int dp(int value) {
        return PlushieStore.dp(this, value);
    }

    private int color(int colorRes) {
        return ContextCompat.getColor(this, colorRes);
    }
}