package com.example.plushiebedtime;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * PlushieStore = everything the app SAVES, plus a few small drawing helpers.
 *
 * All data lives in SharedPreferences on the phone (no database, no server).
 * We save these keys:
 *
 *   "friends"    -> a JSON list of plushies, in bedtime order:
 *                   [{"name":"Mochi","kind":"bear","color":"#F6A6C1","photo":""}, ...]
 *   "hobbies"    -> a JSON object, one entry per date:
 *                   {"2026-11-29": {"done":["draw","read"], "note":"..."}}
 *   "startDay"   -> the "anchor" night for the rotation (a day number)
 *   "startIndex" -> which friend slept with me on that anchor night
 *   "dark"       -> true when black mode is on
 */
public class PlushieStore {

    private static final String PREFS_NAME = "plushie_data";

    // Small shortcut so we don't repeat getSharedPreferences(...) everywhere
    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    // =====================================================================
    // DATES
    // =====================================================================

    /**
     * Turns a date into a plain number: how many days since Jan 1, 1970.
     * Why? Because subtracting two day numbers tells us how many nights
     * are between them, which is all the rotation needs.
     * (month is 1-12 here, like a normal calendar)
     */
    public static long dayNumber(int year, int month, int day) {
        GregorianCalendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        cal.clear();
        cal.set(year, month - 1, day);              // Java months start at 0, so minus 1
        return cal.getTimeInMillis() / (24L * 60 * 60 * 1000);  // milliseconds -> days
    }

    /** Today's day number. */
    public static long todayNumber() {
        Calendar now = Calendar.getInstance();
        return dayNumber(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
    }

    /** A date as text, e.g. "2026-11-29". Used as the key for the hobby log. */
    public static String dateKey(int year, int month, int day) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day);
    }

    // =====================================================================
    // FRIENDS (the plushies) + THE ROTATION
    // =====================================================================

    /** Loads the list of friends. Returns an empty list if none are saved yet. */
    public static JSONArray loadFriends(Context context) {
        try {
            return new JSONArray(prefs(context).getString("friends", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /**
     * Whose turn is it on a given night?
     *
     * We remember ONE anchor night (startDay) and who slept with me that night (startIndex).
     * Each night after that, the turn moves to the next friend, and wraps back to the first.
     *
     *     index = (startIndex + nightsSinceAnchor) mod numberOfFriends
     *
     * Math.floorMod keeps the answer positive, even for nights BEFORE the anchor.
     * Returns -1 when there are no friends yet.
     */
    public static int friendIndexForDay(Context context, long day, int friendCount) {
        if (friendCount == 0) {
            return -1;
        }
        long startDay = prefs(context).getLong("startDay", 0);
        int startIndex = prefs(context).getInt("startIndex", 0);
        long nightsSinceAnchor = day - startDay;
        return (int) Math.floorMod(startIndex + nightsSinceAnchor, (long) friendCount);
    }

    /**
     * Adds a new friend to the END of the bedtime line-up.
     *
     * Before adding, we move the anchor to TODAY and remember who has tonight.
     * That way tonight stays the same, the turns keep going in order,
     * and the new friend's first turn comes right after the current last friend.
     */
    public static void addFriend(Context context, JSONObject newFriend, long today) {
        JSONArray friends = loadFriends(context);

        int tonightIndex = 0;
        if (friends.length() > 0) {
            tonightIndex = friendIndexForDay(context, today, friends.length());
        }

        friends.put(newFriend);

        prefs(context).edit()
                .putString("friends", friends.toString())
                .putLong("startDay", today)
                .putInt("startIndex", tonightIndex)
                .apply();
    }

    /**
     * Saves the whole friends list after a DELETE or a REORDER.
     *
     * tonightIndex = where tonight's buddy sits in the NEW list.
     * We move the anchor to today with that index, so tonight's buddy stays the same
     * and the turns carry on in the new order from there.
     */
    public static void saveFriends(Context context, JSONArray friends, int tonightIndex) {
        prefs(context).edit()
                .putString("friends", friends.toString())
                .putLong("startDay", todayNumber())
                .putInt("startIndex", tonightIndex)
                .apply();
    }

    /** Replaces one friend after EDITING them. Their place in line doesn't change. */
    public static void replaceFriend(Context context, int index, JSONObject friend) {
        JSONArray friends = loadFriends(context);
        try {
            friends.put(index, friend);   // put(index, ...) overwrites that spot
        } catch (JSONException e) {
            return;
        }
        prefs(context).edit().putString("friends", friends.toString()).apply();
    }

    // =====================================================================
    // HOBBY LOG
    // =====================================================================

    /** Loads every logged day: {"2026-11-29": {...}, ...} */
    public static JSONObject loadHobbies(Context context) {
        try {
            return new JSONObject(prefs(context).getString("hobbies", "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /** Loads one day's entry, or null if nothing was logged that day. */
    public static JSONObject loadHobbyDay(Context context, String dateKey) {
        return loadHobbies(context).optJSONObject(dateKey);
    }

    /**
     * Saves one day's hobbies. If nothing is ticked and there's no note,
     * we remove the day instead (so the calendar dot goes away too).
     */
    public static void saveHobbyDay(Context context, String dateKey, JSONArray done, String note) {
        JSONObject all = loadHobbies(context);
        try {
            if (done.length() == 0 && note.trim().isEmpty()) {
                all.remove(dateKey);
            } else {
                JSONObject entry = new JSONObject();
                entry.put("done", done);
                entry.put("note", note.trim());
                all.put(dateKey, entry);
            }
        } catch (JSONException e) {
            // Only happens with invalid keys, which we never use
        }
        prefs(context).edit().putString("hobbies", all.toString()).apply();
    }

    // =====================================================================
    // BLACK MODE
    // =====================================================================

    public static boolean isDark(Context context) {
        return prefs(context).getBoolean("dark", false);
    }

    public static void setDark(Context context, boolean dark) {
        prefs(context).edit().putBoolean("dark", dark).apply();
    }

    // =====================================================================
    // DRAWING HELPERS
    // =====================================================================

    /** Converts dp (the unit we use in XML) to pixels (what Java code needs). */
    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** A filled circle in one color. */
    public static GradientDrawable oval(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(color);
        return shape;
    }

    /** A rounded rectangle with an optional border (use strokePx = 0 for no border). */
    public static GradientDrawable roundedBox(int color, int radiusPx, int strokePx, int strokeColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            shape.setStroke(strokePx, strokeColor);
        }
        return shape;
    }

    /**
     * A soft background color for a friend: their color mixed into the page background.
     * Because the page background changes in black mode, this works in both modes.
     */
    public static int softColor(Context context, String friendHex) {
        int page = ContextCompat.getColor(context, R.color.bg);
        return ColorUtils.blendARGB(page, Color.parseColor(friendHex), 0.25f);
    }

    /**
     * Shows a friend's face in an ImageView.
     *  - If they have a photo, show it cropped into a circle.
     *  - Otherwise draw their sticker: a BODY layer (colored with their color)
     *    with a DETAILS layer (eyes, nose, cheeks) on top.
     */
    public static void showFace(ImageView view, JSONObject friend) {
        Context context = view.getContext();
        String photo = friend.optString("photo", "");

        if (!photo.isEmpty()) {
            view.setBackground(oval(Color.TRANSPARENT));  // gives the view a round outline...
            view.setClipToOutline(true);                   // ...and crops the photo to it
            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            view.setImageURI(Uri.parse(photo));
            return;
        }

        view.setBackground(null);
        view.setClipToOutline(false);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);

        // Pick the two drawables for this kind of plushie
        int bodyRes = R.drawable.face_bear_body;
        int detailsRes = R.drawable.face_bear_details;
        String kind = friend.optString("kind", "bear");
        if (kind.equals("bunny")) {
            bodyRes = R.drawable.face_bunny_body;
            detailsRes = R.drawable.face_bunny_details;
        } else if (kind.equals("cat")) {
            bodyRes = R.drawable.face_cat_body;
            detailsRes = R.drawable.face_cat_details;
        } else if (kind.equals("fox")) {
            bodyRes = R.drawable.face_fox_body;
            detailsRes = R.drawable.face_fox_details;
        } else if (kind.equals("dog")) {
            bodyRes = R.drawable.face_dog_body;
            detailsRes = R.drawable.face_dog_details;
        }

        // mutate() gives us our own copy, so coloring one face doesn't color all of them
        Drawable body = ContextCompat.getDrawable(context, bodyRes).mutate();
        body.setTint(Color.parseColor(friend.optString("color", "#F6A6C1")));
        Drawable details = ContextCompat.getDrawable(context, detailsRes);

        // Stack them: body first, details on top
        view.setImageDrawable(new LayerDrawable(new Drawable[]{body, details}));
    }
}