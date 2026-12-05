package com.rumblewild.game;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class DevPanelActivity extends Activity {
    private static final int REQ_PICK_FILE = 901;

    private ConfigManager config;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private EditText etRepo, etToken, etNews;
    private EditText etHp, etDmg, etSpeed, etRange;
    private EditText etReleaseVer, etChangelog;
    private TextView tvLog;
    private int currentHeroIdx = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = new ConfigManager(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0F172A"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 28, 36, 48);
        scroll.addView(root);

        addTitle(root, "🛠 ПАНЕЛЬ РАЗРАБОТЧИКА — RUMBLE WILD");

        // --- GitHub Settings ---
        addSection(root, "1. Подключение к GitHub (хранится только на этом устройстве)");
        etRepo = addInput(root, "Репозиторий (например: user/rumble-wild)", config.getRepo());
        etToken = addInput(root, "GitHub Personal Access Token (repo + workflow)", config.getToken());
        etToken.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        Button btnSaveGh = makeBtn("Сохранить настройки GitHub", "#2563EB");
        btnSaveGh.setOnClickListener(v -> {
            config.setRepo(etRepo.getText().toString());
            config.setToken(etToken.getText().toString());
            log("Настройки GitHub сохранены локально.");
        });
        root.addView(btnSaveGh);

        // --- Live Balance Editor ---
        addSection(root, "2. Редактор баланса и новостей (OTA)");
        etNews = addInput(root, "Баннер новостей в меню", config.news);

        Spinner spHero = new Spinner(this);
        List<String> names = new ArrayList<>();
        for (HeroStats h : config.heroes) names.add(h.name + " (" + h.role + ")");
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names);
        spHero.setAdapter(adapter);
        spHero.setBackgroundColor(Color.parseColor("#1E293B"));
        root.addView(spHero);

        etHp = addInput(root, "HP бойца", "");
        etDmg = addInput(root, "Урон бойца", "");
        etSpeed = addInput(root, "Скорость бега", "");
        etRange = addInput(root, "Дальность атаки", "");

        spHero.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                currentHeroIdx = pos;
                loadHeroFields();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        loadHeroFields();

        Button btnApplyLocal = makeBtn("Применить баланс локально", "#0D9488");
        btnApplyLocal.setOnClickListener(v -> {
            saveCurrentHeroFields();
            config.saveJsonString(config.toJsonString());
            log("Изменения применены локально (OTA #" + config.configVersion + ").");
        });
        root.addView(btnApplyLocal);

        // --- Visual Map Editor ---
        addSection(root, "3. Редактор карты (тап по клетке меняет тайл)");
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(config.map.cols);
        grid.setRowCount(config.map.rows);
        for (int r = 0; r < config.map.rows; r++) {
            for (int c = 0; c < config.map.cols; c++) {
                final int fr = r, fc = c;
                Button tileBtn = new Button(this);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = 48;
                lp.height = 48;
                lp.setMargins(2, 2, 2, 2);
                tileBtn.setLayoutParams(lp);
                tileBtn.setPadding(0, 0, 0, 0);
                styleTileBtn(tileBtn, config.map.tiles[r][c]);
                tileBtn.setOnClickListener(v -> {
                    int next = (config.map.tiles[fr][fc] + 1) % 4;
                    config.map.tiles[fr][fc] = next;
                    styleTileBtn(tileBtn, next);
                });
                grid.addView(tileBtn);
            }
        }
        root.addView(grid);

        // --- Publish OTA ---
        addSection(root, "4. Публикация обновлений на GitHub");
        Button btnPushOta = makeBtn("🚀 Опубликовать OTA-обновление (game_config.json)", "#16A34A");
        btnPushOta.setOnClickListener(v -> {
            saveCurrentHeroFields();
            config.configVersion++;
            String json = config.toJsonString();
            config.saveJsonString(json);
            log("Отправляю game_config.json (OTA #" + config.configVersion + ") на GitHub...");
            GitHubPublisher.pushFile(
                    config.getRepo(),
                    config.getToken(),
                    "game_config.json",
                    json.getBytes(StandardCharsets.UTF_8),
                    "OTA Balance & Map Update #" + config.configVersion,
                    new GitHubPublisher.PublishCallback() {
                        @Override public void onSuccess(String m) { ui.post(() -> log("✅ " + m)); }
                        @Override public void onError(String e) { ui.post(() -> log("❌ " + e)); }
                    });
        });
        root.addView(btnPushOta);

        // --- Upload any file from phone to GitHub ---
        Button btnUploadFile = makeBtn("📁 Загрузить любой файл с телефона в GitHub (.java / .jpg / .json)", "#7C3AED");
        btnUploadFile.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_PICK_FILE);
        });
        root.addView(btnUploadFile);

        // --- Trigger Full APK Cloud Build ---
        addSection(root, "5. Полное обновление приложения (облачная сборка нового APK)");
        etReleaseVer = addInput(root, "Новая версия APK (например: 1.0.2)", "1.0.2");
        etChangelog = addInput(root, "Что нового в этом патче?", "Новый баланс, карта и улучшения!");

        Button btnTriggerApk = makeBtn("⚡ Собрать и выпустить новый APK (GitHub Actions)", "#EA580C");
        btnTriggerApk.setOnClickListener(v -> {
            String ver = etReleaseVer.getText().toString().trim();
            String logTxt = etChangelog.getText().toString().trim();
            log("Запускаю сборку APK v" + ver + " на GitHub Actions...");
            GitHubPublisher.triggerApkBuild(config.getRepo(), config.getToken(), ver, logTxt,
                    new GitHubPublisher.PublishCallback() {
                        @Override public void onSuccess(String m) { ui.post(() -> log("✅ " + m)); }
                        @Override public void onError(String e) { ui.post(() -> log("❌ " + e)); }
                    });
        });
        root.addView(btnTriggerApk);

        // Log output & Back
        tvLog = new TextView(this);
        tvLog.setTextColor(Color.parseColor("#A7F3D0"));
        tvLog.setTextSize(15f);
        tvLog.setPadding(16, 20, 16, 20);
        tvLog.setText("Готов к работе.");
        root.addView(tvLog);

        Button btnClose = makeBtn("← Вернуться в игру", "#475569");
        btnClose.setOnClickListener(v -> finish());
        root.addView(btnClose);

        setContentView(scroll);
    }

    private void loadHeroFields() {
        if (config.heroes.isEmpty()) return;
        HeroStats h = config.heroes.get(currentHeroIdx);
        etHp.setText(String.valueOf(h.maxHp));
        etDmg.setText(String.valueOf(h.damage));
        etSpeed.setText(String.valueOf((int) h.speed));
        etRange.setText(String.valueOf((int) h.range));
    }

    private void saveCurrentHeroFields() {
        config.news = etNews.getText().toString();
        if (config.heroes.isEmpty()) return;
        HeroStats h = config.heroes.get(currentHeroIdx);
        try { h.maxHp = Integer.parseInt(etHp.getText().toString().trim()); } catch (Exception ignored) {}
        try { h.damage = Integer.parseInt(etDmg.getText().toString().trim()); } catch (Exception ignored) {}
        try { h.speed = Float.parseFloat(etSpeed.getText().toString().trim()); } catch (Exception ignored) {}
        try { h.range = Float.parseFloat(etRange.getText().toString().trim()); } catch (Exception ignored) {}
    }

    private void styleTileBtn(Button b, int tile) {
        if (tile == GameMap.TILE_WALL) b.setBackgroundColor(Color.parseColor("#78350F"));
        else if (tile == GameMap.TILE_BUSH) b.setBackgroundColor(Color.parseColor("#15803D"));
        else if (tile == GameMap.TILE_GEM_MINE) b.setBackgroundColor(Color.parseColor("#7E22CE"));
        else b.setBackgroundColor(Color.parseColor("#86EFAC"));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            String fileName = getFileName(uri);
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
                log("Загружаю " + fileName + " в репозиторий...");
                GitHubPublisher.pushFile(config.getRepo(), config.getToken(), fileName, bos.toByteArray(),
                        "Upload " + fileName + " from DevPanel",
                        new GitHubPublisher.PublishCallback() {
                            @Override public void onSuccess(String m) { ui.post(() -> log("✅ " + m)); }
                            @Override public void onError(String e) { ui.post(() -> log("❌ " + e)); }
                        });
            } catch (Exception e) {
                log("❌ Ошибка чтения файла: " + e.getMessage());
            }
        }
    }

    private String getFileName(Uri uri) {
        String result = "uploaded_file";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) result = c.getString(idx);
            }
        } catch (Exception ignored) {}
        return result;
    }

    private void addTitle(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#FACC15"));
        tv.setTextSize(24f);
        tv.setPadding(0, 0, 0, 18);
        parent.addView(tv);
    }

    private void addSection(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#38BDF8"));
        tv.setTextSize(18f);
        tv.setPadding(0, 24, 0, 8);
        parent.addView(tv);
    }

    private EditText addInput(LinearLayout parent, String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor("#64748B"));
        et.setText(value);
        et.setTextColor(Color.WHITE);
        et.setBackgroundColor(Color.parseColor("#1E293B"));
        et.setPadding(20, 16, 20, 16);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 6, 0, 10);
        et.setLayoutParams(lp);
        parent.addView(et);
        return et;
    }

    private Button makeBtn(String text, String colorHex) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor(colorHex));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 10, 0, 10);
        b.setLayoutParams(lp);
        return b;
    }

    private void log(String msg) {
        tvLog.setText(msg);
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
