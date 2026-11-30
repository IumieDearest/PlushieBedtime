package com.example.plushiebedtime;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * "NEW FRIEND?" SCREEN (also used to EDIT a friend)
 * Type a name, pick a sticker (bear / bunny / cat / fox / dog) or a photo, pick a color, save.
 *
 *  - Opened normally      -> adds a new friend to the END of the bedtime line-up.
 *  - Opened with "editIndex" (from the My plushies screen)
 *                         -> loads that friend, and saving updates them instead.
 */
public class NewFriendActivity extends AppCompatActivity {

    // The seven color choices (orange and cocoa are nice for a fox or a dog)
    private static final String[] COLORS = {"#F6A6C1", "#9FCBF2", "#F7D27A", "#A8DFC4", "#CDB8F0", "#F9A66C", "#C8A589"};
    private static final String[] COLOR_NAMES = {"Pink", "Sky blue", "Butter", "Mint", "Lilac", "Orange", "Cocoa"};

    // What the user has picked so far
    private String chosenKind = "bear";
    private String chosenColor = "#A8DFC4";
    private String chosenPhoto = "";   // empty = use the sticker instead

    // -1 = adding a new friend. 0 or more = editing the friend at that position.
    private int editIndex = -1;

    /**
     * Opens the phone's file picker for an image.
     * takePersistableUriPermission lets us keep showing the photo after the app restarts.
     */
    private final ActivityResultLauncher<String[]> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) {
                    return;   // user backed out without picking
                }
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                chosenPhoto = uri.toString();
                refresh();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_friend);

        findViewById(R.id.buttonBack).setOnClickListener(v -> finish());

        // Sticker buttons: picking one also clears any chosen photo
        findViewById(R.id.stickerBear).setOnClickListener(v -> {
            chosenKind = "bear";
            chosenPhoto = "";
            refresh();
        });
        findViewById(R.id.stickerBunny).setOnClickListener(v -> {
            chosenKind = "bunny";
            chosenPhoto = "";
            refresh();
        });
        findViewById(R.id.stickerCat).setOnClickListener(v -> {
            chosenKind = "cat";
            chosenPhoto = "";
            refresh();
        });
        findViewById(R.id.stickerFox).setOnClickListener(v -> {
            chosenKind = "fox";
            chosenPhoto = "";
            refresh();
        });
        findViewById(R.id.stickerDog).setOnClickListener(v -> {
            chosenKind = "dog";
            chosenPhoto = "";
            refresh();
        });
        findViewById(R.id.buttonPhoto).setOnClickListener(v -> pickPhoto.launch(new String[]{"image/*"}));

        // Color dots are made in code, one per color
        LinearLayout colorRow = findViewById(R.id.colorRow);
        for (int i = 0; i < COLORS.length; i++) {
            final String hex = COLORS[i];
            View dot = new View(this);
            dot.setTag(hex);                                 // remember which color this dot is
            dot.setContentDescription(COLOR_NAMES[i]);
            dot.setOnClickListener(v -> {
                chosenColor = hex;
                refresh();
            });
            // 40dp dots with 8dp gaps so all seven fit across the screen
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(40), dp(40));
            params.setMarginEnd(dp(8));
            colorRow.addView(dot, params);
        }

        // "They'll join the bedtime line-up right after ___."
        JSONArray friends = PlushieStore.loadFriends(this);
        TextView textInfo = findViewById(R.id.textInfo);
        if (friends.length() == 0) {
            textInfo.setText("They'll be your very first bedtime buddy!");
        } else {
            String lastName = friends.optJSONObject(friends.length() - 1).optString("name");
            textInfo.setText("They'll join the bedtime line-up right after " + lastName + ".");
        }

        // ---- EDIT MODE: fill everything in with the friend's current details ----
        editIndex = getIntent().getIntExtra("editIndex", -1);
        if (editIndex >= 0 && editIndex < friends.length()) {
            JSONObject friend = friends.optJSONObject(editIndex);
            chosenKind = friend.optString("kind", "bear");
            chosenColor = friend.optString("color", "#F6A6C1");
            chosenPhoto = friend.optString("photo", "");

            EditText editName = findViewById(R.id.editName);
            editName.setText(friend.optString("name"));

            TextView textTitle = findViewById(R.id.textTitle);
            textTitle.setText("Edit friend");
            TextView buttonSave = findViewById(R.id.buttonSave);
            buttonSave.setText("Save changes");
            findViewById(R.id.infoBox).setVisibility(View.GONE);   // they're already in the line-up
        }

        findViewById(R.id.buttonSave).setOnClickListener(v -> save());

        refresh();
    }

    /** Redraws the preview, sticker buttons and color dots to match what's picked. */
    private void refresh() {
        int chosen = Color.parseColor(chosenColor);
        int accent = color(R.color.accent);
        int card = color(R.color.card);

        // Big preview + its dashed ring in the chosen color
        PlushieStore.showFace(findViewById(R.id.imagePreview), makeFriend(""));
        GradientDrawable ring = PlushieStore.oval(card);
        ring.setStroke(dp(3), chosen, dp(8), dp(6));   // width, color, dash length, gap
        findViewById(R.id.previewRing).setBackground(ring);

        // Each sticker button shows its face in the chosen color, with a ring if selected
        boolean usingPhoto = !chosenPhoto.isEmpty();
        drawSticker(R.id.stickerBear, R.id.faceBear, "bear", !usingPhoto && chosenKind.equals("bear"));
        drawSticker(R.id.stickerBunny, R.id.faceBunny, "bunny", !usingPhoto && chosenKind.equals("bunny"));
        drawSticker(R.id.stickerCat, R.id.faceCat, "cat", !usingPhoto && chosenKind.equals("cat"));
        drawSticker(R.id.stickerFox, R.id.faceFox, "fox", !usingPhoto && chosenKind.equals("fox"));
        drawSticker(R.id.stickerDog, R.id.faceDog, "dog", !usingPhoto && chosenKind.equals("dog"));

        // Photo button: solid purple ring when a photo is chosen, dashed otherwise
        View buttonPhoto = findViewById(R.id.buttonPhoto);
        if (usingPhoto) {
            buttonPhoto.setBackground(PlushieStore.roundedBox(card, dp(20), dp(3), accent));
        } else {
            buttonPhoto.setBackgroundResource(R.drawable.bg_dashed);
        }

        // Color dots: the chosen one gets a purple ring
        LinearLayout colorRow = findViewById(R.id.colorRow);
        for (int i = 0; i < colorRow.getChildCount(); i++) {
            View dot = colorRow.getChildAt(i);
            String hex = (String) dot.getTag();
            GradientDrawable circle = PlushieStore.oval(Color.parseColor(hex));
            if (hex.equals(chosenColor)) {
                circle.setStroke(dp(4), accent);
            }
            dot.setBackground(circle);
        }
    }

    /** One sticker button: its face + a purple ring if selected, a soft border if not. */
    private void drawSticker(int buttonId, int faceId, String kind, boolean selected) {
        FrameLayout button = findViewById(buttonId);
        int borderColor = selected ? color(R.color.accent) : color(R.color.border);
        button.setBackground(PlushieStore.roundedBox(color(R.color.card), dp(20), dp(3), borderColor));

        JSONObject sample = new JSONObject();
        try {
            sample.put("kind", kind);
            sample.put("color", chosenColor);
        } catch (JSONException e) {
            // can't happen with plain text values
        }
        PlushieStore.showFace(findViewById(faceId), sample);
    }

    /** Packs the current choices into a friend object: {"name","kind","color","photo"} */
    private JSONObject makeFriend(String name) {
        JSONObject friend = new JSONObject();
        try {
            friend.put("name", name);
            friend.put("kind", chosenKind);
            friend.put("color", chosenColor);
            friend.put("photo", chosenPhoto);
        } catch (JSONException e) {
            // can't happen with plain text values
        }
        return friend;
    }

    /** Checks the name, saves the friend, and goes back home. */
    private void save() {
        EditText editName = findViewById(R.id.editName);
        String name = editName.getText().toString().trim();

        if (name.isEmpty()) {
            editName.setError("Give your friend a name!");
            return;
        }

        if (editIndex >= 0) {
            // Editing: overwrite the friend in the same spot
            PlushieStore.replaceFriend(this, editIndex, makeFriend(name));
            Toast.makeText(this, "Saved changes to " + name + "!", Toast.LENGTH_SHORT).show();
        } else {
            // Adding: join the end of the line-up
            PlushieStore.addFriend(this, makeFriend(name), PlushieStore.todayNumber());
            Toast.makeText(this, "Welcome home, " + name + "!", Toast.LENGTH_SHORT).show();
        }
        finish();   // back to the previous screen, which refreshes in onResume()
    }

    private int dp(int value) {
        return PlushieStore.dp(this, value);
    }

    private int color(int colorRes) {
        return ContextCompat.getColor(this, colorRes);
    }
}