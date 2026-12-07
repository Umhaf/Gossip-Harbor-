package com.legend.gossipstyle.test;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Random;

public class MainActivity extends Activity implements BoardView.Listener {

    // ---------- Game constants ----------
    static final int COLS = 6, ROWS = 7;
    static final String[] ICONS = {"", "🐚", "🐟", "🦀", "⛵", "🚢", "🏝️", "🏰", "👑"};

    static final String[] TASK_NAMES = {
            "Spawn 10 items", "Merge 5 times", "Create a level 4 item"};
    static final int[] TASK_GOAL = {10, 5, 1};
    static final int[] TASK_REWARD = {10, 15, 20};

    // ---------- State (saved on this device) ----------
    int energy = 100, tokens = 0, gems = 50, level = 1;
    boolean vip = false;
    long energyStamp = System.currentTimeMillis();
    int[] board = new int[COLS * ROWS];
    int[] progress = new int[3];
    boolean[] claimed = new boolean[3];
    int dayKey = 0;

    SharedPreferences prefs;
    Handler handler = new Handler(Looper.getMainLooper());
    Random rnd = new Random();
    BoardView boardView;

    LinearLayout root, content, stats;

    final int navy = Color.rgb(27, 42, 72);
    final int blue = Color.rgb(74, 130, 190);
    final int cream = Color.rgb(255, 248, 230);

    // ---------- Lifecycle ----------
    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("harbor_merge", MODE_PRIVATE);
        load();
        checkDay();
        regen();
        showPlay();
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkDay();
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        save();
    }

    final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            refreshStats();
            handler.postDelayed(this, 1000);
        }
    };

    // ---------- Game rules ----------
    int maxEnergy() { return vip ? 120 : 100; }

    long regenMs() { return vip ? 30000L : 60000L; }

    void regen() {
        long now = System.currentTimeMillis();
        if (energy >= maxEnergy()) {
            energyStamp = now;
            return;
        }
        long gained = (now - energyStamp) / regenMs();
        if (gained > 0) {
            energy = (int) Math.min(maxEnergy(), energy + gained);
            energyStamp += gained * regenMs();
            if (energy >= maxEnergy()) energyStamp = now;
            save();
        }
    }

    int secondsToNextEnergy() {
        if (energy >= maxEnergy()) return 0;
        long left = regenMs() - (System.currentTimeMillis() - energyStamp);
        return (int) Math.max(0, left / 1000);
    }

    void checkDay() {
        Calendar c = Calendar.getInstance();
        int key = c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR);
        if (key != dayKey) {
            dayKey = key;
            progress = new int[3];
            claimed = new boolean[3];
            save();
        }
    }

    void spawn() {
        regen();
        if (energy < 1) {
            toast("No energy. Wait, or buy energy with gems.");
            return;
        }
        ArrayList<Integer> empty = new ArrayList<>();
        for (int i = 0; i < board.length; i++) if (board[i] == 0) empty.add(i);
        if (empty.isEmpty()) {
            toast("Board is full — merge some items!");
            return;
        }
        energy--;
        board[empty.get(rnd.nextInt(empty.size()))] = rnd.nextInt(100) < 15 ? 2 : 1;
        progress[0]++;
        update();
        if (boardView != null) boardView.invalidate();
    }

    void buyEnergy() {
        if (gems >= 10) {
            gems -= 10;
            energy += 20;
            update();
        } else {
            toast("You need 10 gems.");
        }
    }

    // BoardView.Listener
    @Override
    public void onMerge(int newLevel) {
        progress[1]++;
        if (newLevel >= 4) progress[2] = 1;
        if (newLevel >= 5) gems += 2;
        if (newLevel > level) level = newLevel;
        update();
    }

    @Override
    public void onSell() {
        gems += 10;
        update();
        toast("Sold! +10 gems");
    }

    @Override
    public void onChanged() {
        save();
    }

    // ---------- Storage ----------
    void load() {
        energy = prefs.getInt("energy", 100);
        gems = prefs.getInt("gems", 50);
        tokens = prefs.getInt("tokens", 0);
        level = prefs.getInt("level", 1);
        vip = prefs.getBoolean("vip", false);
        energyStamp = prefs.getLong("stamp", System.currentTimeMillis());
        dayKey = prefs.getInt("day", 0);
        for (int i = 0; i < 3; i++) {
            progress[i] = prefs.getInt("p" + i, 0);
            claimed[i] = prefs.getBoolean("c" + i, false);
        }
        String s = prefs.getString("board", "");
        String[] parts = s.isEmpty() ? new String[0] : s.split(",");
        if (parts.length == board.length) {
            try {
                for (int i = 0; i < board.length; i++) board[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                board = new int[COLS * ROWS];
            }
        } else {
            // Starter items for a new game
            board[0] = 1; board[1] = 1; board[COLS] = 1; board[COLS + 1] = 2;
        }
    }

    void save() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < board.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(board[i]);
        }
        SharedPreferences.Editor ed = prefs.edit()
                .putInt("energy", energy)
                .putInt("gems", gems)
                .putInt("tokens", tokens)
                .putInt("level", level)
                .putBoolean("vip", vip)
                .putLong("stamp", energyStamp)
                .putInt("day", dayKey)
                .putString("board", sb.toString());
        for (int i = 0; i < 3; i++) {
            ed.putInt("p" + i, progress[i]);
            ed.putBoolean("c" + i, claimed[i]);
        }
        ed.apply();
    }

    void update() {
        save();
        refreshStats();
    }

    // ---------- UI helpers ----------
    int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    GradientDrawable bg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    TextView text(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(6), dp(8), dp(6));
        return t;
    }

    Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setBackground(bg(blue, 24));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    void base(String title) {
        boardView = null;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cream);
        root.setPadding(dp(12), dp(12), dp(12), dp(8));
        setContentView(root);

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(
                    dp(12) + insets.getSystemWindowInsetLeft(),
                    dp(12) + insets.getSystemWindowInsetTop(),
                    dp(12) + insets.getSystemWindowInsetRight(),
                    dp(8) + insets.getSystemWindowInsetBottom());
            return insets;
        });

        TextView heading = text("⚓ HARBOR MERGE", 22, Color.WHITE, true);
        heading.setBackground(bg(navy, 16));
        root.addView(heading, new LinearLayout.LayoutParams(-1, dp(52)));

        root.addView(text(title, 17, navy, true));

        stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setGravity(Gravity.CENTER);
        stats.setBackground(bg(Color.WHITE, 14));
        root.addView(stats, new LinearLayout.LayoutParams(-1, dp(52)));
        refreshStats();

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(8), 0, dp(8));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER);
        nav.setBackground(bg(navy, 14));
        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(52)));
        addNav(nav, "Home", this::showHome);
        addNav(nav, "Play", this::showPlay);
        addNav(nav, "Tasks", this::showTasks);
        addNav(nav, "VIP", this::showVip);
        addNav(nav, "Test", this::showAdmin);
    }

    void refreshStats() {
        if (stats == null) return;
        regen();
        stats.removeAllViews();
        String e = "⚡ " + energy + "/" + maxEnergy();
        if (energy < maxEnergy()) {
            int s = secondsToNextEnergy();
            e += "\n+1 in " + s + "s";
        }
        TextView et = text(e, 13, navy, true);
        stats.addView(et, new LinearLayout.LayoutParams(0, -1, 1.4f));
        stats.addView(text("💎 " + gems, 14, navy, true), new LinearLayout.LayoutParams(0, -1, 1));
        stats.addView(text("🎟️ " + tokens, 14, navy, true), new LinearLayout.LayoutParams(0, -1, 1));
        stats.addView(text("⭐ " + level, 14, navy, true), new LinearLayout.LayoutParams(0, -1, 0.8f));
    }

    void addNav(LinearLayout nav, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(11);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(v -> action.run());
        nav.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
    }

    void card(String title, String desc, String button, Runnable action) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(10), dp(10), dp(10), dp(10));
        c.setBackground(bg(Color.WHITE, 16));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(0, dp(6), 0, dp(6));
        content.addView(c, cp);
        c.addView(text(title, 18, navy, true));
        c.addView(text(desc, 14, Color.DKGRAY, false));
        c.addView(button(button, action), new LinearLayout.LayoutParams(-1, dp(48)));
    }

    // ---------- Screens ----------
    void showHome() {
        base("Welcome to your harbor");
        content.addView(text("🌅 YOUR HARBOR", 24, navy, true));
        content.addView(text("Merge sea treasures, finish daily tasks and grow your harbor.", 14, Color.DKGRAY, false));

        card("🌊 Merge Board", "Spawn items and merge matching ones to reach the 👑.", "Play now", this::showPlay);
        card("🎄 Daily Tasks", "Finish tasks to collect season tokens.", "Open tasks", this::showTasks);
        card("👑 VIP Club", vip ? "VIP: ACTIVE — faster energy, bigger energy bar" : "VIP: LOCKED",
                "View VIP", this::showVip);
    }

    void showPlay() {
        base("🌊 Merge Board");
        content.addView(text("Drag matching items together. Tap a 👑 to sell it.", 13, Color.DKGRAY, false));

        boardView = new BoardView(this, COLS, ROWS, board, ICONS, this);
        content.addView(boardView, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1);
        lp.setMargins(dp(4), dp(10), dp(4), 0);
        row.addView(button("➕ Spawn (1⚡)", this::spawn), lp);
        row.addView(button("Buy 20⚡ (10💎)", this::buyEnergy), lp);
        content.addView(row, new LinearLayout.LayoutParams(-1, -2));

        content.addView(text("Chain: 🐚 → 🐟 → 🦀 → ⛵ → 🚢 → 🏝️ → 🏰 → 👑", 14, navy, true));
    }

    void showTasks() {
        base("🎄 Daily Tasks");
        content.addView(text("Tasks reset every day.", 14, Color.DKGRAY, false));

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            int p = Math.min(progress[i], TASK_GOAL[i]);
            boolean done = progress[i] >= TASK_GOAL[i];
            String btn = claimed[i] ? "Claimed ✔" : (done ? "Claim reward" : "In progress");
            card(TASK_NAMES[i],
                    "Progress: " + p + "/" + TASK_GOAL[i] + " • Reward: +" + TASK_REWARD[i] + " tokens",
                    btn,
                    () -> {
                        if (claimed[idx]) return;
                        if (progress[idx] >= TASK_GOAL[idx]) {
                            claimed[idx] = true;
                            tokens += TASK_REWARD[idx];
                            update();
                            showTasks();
                        } else {
                            toast("Not finished yet.");
                        }
                    });
        }

        card("🎁 Reward chest", "Cost: 15 tokens • Reward: 20 gems", "Open chest", () -> {
            if (tokens >= 15) {
                tokens -= 15;
                gems += 20;
                update();
                showTasks();
            } else {
                toast("You need 15 tokens.");
            }
        });
    }

    void showVip() {
        base("👑 VIP Club");
        content.addView(text(vip ? "⭐ VIP: ACTIVE" : "VIP: STANDARD", 22, navy, true));
        content.addView(text("Local demo entitlement. No real purchase.", 14, Color.DKGRAY, false));

        card("VIP benefits",
                "• Energy bar up to 120\n• Energy refills every 30s\n• +25 tokens on activation",
                vip ? "VIP is active" : "Activate VIP",
                () -> {
                    if (!vip) {
                        vip = true;
                        tokens += 25;
                        update();
                    }
                    showVip();
                });

        card("VIP daily gift", "Claim a gift of 30 gems.", "Claim 30 gems", () -> {
            if (vip) {
                gems += 30;
                update();
                showVip();
            } else {
                toast("Activate VIP first.");
            }
        });
    }

    void showAdmin() {
        base("🛠️ Test Controls");
        content.addView(text("These controls only affect this game on this device.", 14, Color.DKGRAY, false));

        card("Energy", "Current: " + energy, "+100 Energy",
                () -> { energy += 100; update(); showAdmin(); });
        card("Gems", "Current: " + gems, "+500 Gems",
                () -> { gems += 500; update(); showAdmin(); });
        card("Tokens", "Current: " + tokens, "+100 Tokens",
                () -> { tokens += 100; update(); showAdmin(); });
        card("Reset VIP", "Turn VIP off.", "Reset VIP",
                () -> { vip = false; update(); showAdmin(); });
        card("Reset everything", "Start a brand new game.", "Reset game", () -> {
            energy = 100; gems = 50; tokens = 0; level = 1; vip = false;
            energyStamp = System.currentTimeMillis();
            board = new int[COLS * ROWS];
            board[0] = 1; board[1] = 1; board[COLS] = 1; board[COLS + 1] = 2;
            progress = new int[3];
            claimed = new boolean[3];
            update();
            showPlay();
        });
    }
}
