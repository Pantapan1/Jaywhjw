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
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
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

/**
 * RUMBLE WILD MEGA DEV STUDIO — 60+ встроенных функций и редакторов:
 * Вкладка 1: GitHub & Облачные обновления (OTA + APK + Загрузка файлов)
 * Вкладка 2: Конструктор Бойцов + Встроенный Пиксель-Редактор спрайтов (16x16)
 * Вкладка 3: Редактор Карт (с зеркальной симметрией и генератором леса)
 * Вкладка 4: Конструктор Новых Блоков (Лава, Лёд, Батут, Лечение, Разрушаемость)
 * Вкладка 5: Редактор Физики и Движка (12 параметров)
 * Вкладка 6: Магазин и Экономика (добавление товаров, чит валюты, x2 ивенты)
 * Вкладка 7: Настоящий Онлайн и Сервер (WebSocket, Тикрейт, Регион, Пинг)
 * Вкладка 8: Ивенты, Модификаторы, Ночной режим и Техработы
 */
public class DevPanelActivity extends Activity {
    private static final int REQ_PICK_FILE = 901;

    private ConfigManager config;
    private PlayerProfile profile;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout contentArea;
    private TextView tvLog;
    private int selectedHeroIdx = 0;
    private int selectedBrushTileId = 1;
    private boolean mirrorSymmetry = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = new ConfigManager(this);
        profile = new PlayerProfile(this);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.parseColor("#0F172A"));

        // Top Bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(20, 14, 20, 10);
        Button btnExit = makeSmallBtn("← ИГРА", "#475569");
        btnExit.setOnClickListener(v -> finish());
        top.addView(btnExit);

        TextView title = new TextView(this);
        title.setText("  🛠 RUMBLE WILD LIVEOPS STUDIO (60+ ФУНКЦИЙ)");
        title.setTextColor(Color.parseColor("#FACC15"));
        title.setTextSize(19f);
        top.addView(title);
        outer.addView(top);

        // 8 Tab Buttons
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(16, 4, 16, 10);
        String[] tabNames = {
            "🚀 GitHub/OTA", "🐾 Бойцы+Спрайт", "🗺 Карта", "🧱 Блоки",
            "⚙ Физика", "🛒 Магазин", "🌐 Онлайн", "🎉 Ивенты"
        };
        for (int i = 0; i < tabNames.length; i++) {
            final int idx = i;
            Button tb = makeSmallBtn(tabNames[i], "#1E293B");
            tb.setOnClickListener(v -> openTab(idx));
            tabs.addView(tb);
        }
        tabScroll.addView(tabs);
        outer.addView(tabScroll);

        // Status Log
        tvLog = new TextView(this);
        tvLog.setTextColor(Color.parseColor("#4ADE80"));
        tvLog.setBackgroundColor(Color.parseColor("#020617"));
        tvLog.setPadding(24, 10, 24, 10);
        tvLog.setText("Готов к редактированию. Версия OTA #" + config.configVersion);
        outer.addView(tvLog);

        // Scrollable Content
        ScrollView sv = new ScrollView(this);
        contentArea = new LinearLayout(this);
        contentArea.setOrientation(LinearLayout.VERTICAL);
        contentArea.setPadding(28, 16, 28, 60);
        sv.addView(contentArea);
        outer.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(outer);
        openTab(0);
    }

    private void openTab(int tab) {
        contentArea.removeAllViews();
        switch (tab) {
            case 0: buildGitHubTab(); break;
            case 1: buildHeroCreatorTab(); break;
            case 2: buildMapEditorTab(); break;
            case 3: buildBlockCreatorTab(); break;
            case 4: buildPhysicsTab(); break;
            case 5: buildShopTab(); break;
            case 6: buildOnlineTab(); break;
            case 7: buildEventsTab(); break;
        }
    }

    // ==================== TAB 0: GITHUB & CLOUD UPDATES ====================
    private void buildGitHubTab() {
        addHeader("1. GitHub Репозиторий, PIN и Безопасность");
        EditText etRepo = addInput("Репозиторий (owner/repo)", config.getRepo());
        EditText etToken = addInput("GitHub Token (repo + workflow)", config.getToken());
        etToken.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText etPin = addInput("PIN-код входа в панель", config.getDevPin());

        addBtn("💾 Сохранить настройки GitHub и PIN", "#2563EB", v -> {
            config.setRepo(etRepo.getText().toString());
            config.setToken(etToken.getText().toString());
            config.setDevPin(etPin.getText().toString());
            log("Настройки GitHub и PIN сохранены!");
        });

        addHeader("2. Мгновенная публикация OTA-обновления (всем игрокам)");
        addBtn("🚀 Опубликовать game_config.json (OTA #" + (config.configVersion + 1) + ")", "#16A34A", v -> {
            config.configVersion++;
            String json = config.toJsonString();
            config.saveJsonString(json);
            log("Публикую OTA #" + config.configVersion + " на GitHub...");
            GitHubPublisher.pushFile(config.getRepo(), config.getToken(), "game_config.json",
                    json.getBytes(StandardCharsets.UTF_8), "LiveOps OTA Update #" + config.configVersion,
                    new GitHubPublisher.PublishCallback() {
                        @Override public void onSuccess(String m) { ui.post(() -> log("✅ " + m)); }
                        @Override public void onError(String e) { ui.post(() -> log("❌ " + e)); }
                    });
        });

        addBtn("📁 Загрузить любой файл с телефона в GitHub (.java / .png / .jpg / .json)", "#7C3AED", v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_PICK_FILE);
        });

        addHeader("3. Облачная сборка и релиз нового APK (GitHub Actions)");
        EditText etVer = addInput("Новая версия APK (например: 2.0.1)", "2.0.1");
        EditText etLog = addInput("Список изменений (Changelog)", "Новые бойцы, блоки, физика и баланс!");
        addBtn("⚡ Собрать и выпустить новый APK", "#EA580C", v -> {
            log("Запускаю облачную сборку APK...");
            GitHubPublisher.triggerApkBuild(config.getRepo(), config.getToken(),
                    etVer.getText().toString().trim(), etLog.getText().toString().trim(),
                    new GitHubPublisher.PublishCallback() {
                        @Override public void onSuccess(String m) { ui.post(() -> log("✅ " + m)); }
                        @Override public void onError(String e) { ui.post(() -> log("❌ " + e)); }
                    });
        });

        addHeader("4. Сервисные инструменты");
        addBtn("♻ Сбросить локальный OTA-кэш к заводскому", "#DC2626", v -> {
            config.resetLocalCache();
            log("Локальный кэш сброшен к встроенному конфигу.");
        });
    }

    // ==================== TAB 1: HERO CREATOR + PIXEL SPRITE PAINTER ====================
    private void buildHeroCreatorTab() {
        addHeader("Конструктор персонажей и встроенный редактор спрайтов");
        List<String> names = new ArrayList<>();
        for (HeroStats h : config.heroes) names.add(h.name + " [" + h.rarity + "]");
        Spinner sp = new Spinner(this);
        sp.setBackgroundColor(Color.parseColor("#1E293B"));
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        if (selectedHeroIdx >= config.heroes.size()) selectedHeroIdx = 0;
        sp.setSelection(selectedHeroIdx);
        contentArea.addView(sp);

        HeroStats h = config.heroes.get(selectedHeroIdx);
        EditText etName = addInput("Имя бойца", h.name);
        EditText etRole = addInput("Роль (Боец / Стрелок / Танк / Метатель)", h.role);
        EditText etRarity = addInput("Редкость (СТАРТОВЫЙ / РЕДКИЙ / ЭПИЧЕСКИЙ / МИФИЧЕСКИЙ / ЛЕГЕНДАРНЫЙ)", h.rarity);
        EditText etColor = addInput("Цвет HEX (#38BDF8)", h.colorHex);
        EditText etHp = addInput("Здоровье (HP)", String.valueOf(h.maxHp));
        EditText etDmg = addInput("Урон основной атаки", String.valueOf(h.damage));
        EditText etSpd = addInput("Скорость бега", String.valueOf((int) h.speed));
        EditText etRng = addInput("Дальность атаки", String.valueOf((int) h.range));
        EditText etRel = addInput("Перезарядка (мс)", String.valueOf(h.reloadMs));
        EditText etPSpd = addInput("Скорость снаряда", String.valueOf((int) h.projSpeed));
        EditText etPSize = addInput("Размер снаряда", String.valueOf((int) h.projSize));
        EditText etType = addInput("Тип атаки (MELEE / SNIPER / SHOTGUN / THROWER / LASER / HEAL_WAVE / BOOMERANG)", h.attackType);
        EditText etUlt = addInput("Название ульты", h.ultName);
        EditText etUltMult = addInput("Множитель урона ульты", String.valueOf(h.ultDamageMult));
        EditText etPriceC = addInput("Цена в монетах", String.valueOf(h.priceCoins));
        EditText etPriceG = addInput("Цена в самоцветах", String.valueOf(h.priceGems));
        CheckBox cbEnabled = addCheck("Боец включён в игре", h.enabled);

        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            boolean first = true;
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (first) { first = false; return; }
                selectedHeroIdx = pos;
                openTab(1);
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        addBtn("💾 Сохранить параметры бойца", "#0D9488", v -> {
            h.name = etName.getText().toString();
            h.role = etRole.getText().toString();
            h.rarity = etRarity.getText().toString().toUpperCase();
            h.colorHex = etColor.getText().toString();
            try { h.color = Color.parseColor(h.colorHex); } catch (Exception ignored) {}
            h.maxHp = parseInt(etHp, h.maxHp);
            h.damage = parseInt(etDmg, h.damage);
            h.speed = parseFloat(etSpd, h.speed);
            h.range = parseFloat(etRng, h.range);
            h.reloadMs = parseInt(etRel, h.reloadMs);
            h.projSpeed = parseFloat(etPSpd, h.projSpeed);
            h.projSize = parseFloat(etPSize, h.projSize);
            h.attackType = etType.getText().toString().trim().toUpperCase();
            h.ultName = etUlt.getText().toString();
            h.ultDamageMult = parseFloat(etUltMult, h.ultDamageMult);
            h.priceCoins = parseInt(etPriceC, h.priceCoins);
            h.priceGems = parseInt(etPriceG, h.priceGems);
            h.enabled = cbEnabled.isChecked();
            config.saveJsonString(config.toJsonString());
            log("Боец " + h.name + " сохранён!");
        });

        addBtn("➕ СОЗДАТЬ НОВОГО БОЙЦА", "#16A34A", v -> {
            HeroStats nh = new HeroStats();
            nh.id = "custom_" + (config.heroes.size() + 1);
            nh.name = "Новый Герой #" + (config.heroes.size() + 1);
            nh.role = "Маг"; nh.rarity = "МИФИЧЕСКИЙ";
            nh.colorHex = "#EC4899"; nh.color = Color.parseColor("#EC4899");
            nh.maxHp = 4000; nh.damage = 1100; nh.speed = 320; nh.range = 420;
            nh.reloadMs = 950; nh.projSpeed = 820; nh.projSize = 18;
            nh.attackType = "BOOMERANG"; nh.ultName = "Мега-Бумеранг"; nh.ultDamageMult = 1.6f;
            config.heroes.add(nh);
            selectedHeroIdx = config.heroes.size() - 1;
            config.saveJsonString(config.toJsonString());
            log("Создан новый боец! Настрой его и нарисуй спрайт ниже.");
            openTab(1);
        });

        if (config.heroes.size() > 1) {
            addBtn("🗑 Удалить этого бойца", "#DC2626", v -> {
                config.heroes.remove(selectedHeroIdx);
                selectedHeroIdx = 0;
                config.saveJsonString(config.toJsonString());
                log("Боец удалён.");
                openTab(1);
            });
        }

        // Built-in 16x16 Pixel Sprite Editor!
        addHeader("🎨 Встроенный рисовальщик внешности бойца (16x16)");
        SpriteEditorView painter = new SpriteEditorView(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(420, 420);
        plp.setMargins(0, 12, 0, 12);
        contentArea.addView(painter, plp);

        LinearLayout pal = new LinearLayout(this);
        pal.setOrientation(LinearLayout.HORIZONTAL);
        String[] colors = {"#38BDF8", "#F43F5E", "#FACC15", "#22C55E", "#A855F7", "#F97316", "#FFFFFF", "#0F172A"};
        for (String hex : colors) {
            Button cb = makeSmallBtn("  ", hex);
            cb.setOnClickListener(v -> { painter.eraser = false; painter.brushColor = Color.parseColor(hex); });
            pal.addView(cb);
        }
        Button btnErase = makeSmallBtn("Ластик", "#475569");
        btnErase.setOnClickListener(v -> painter.eraser = true);
        pal.addView(btnErase);
        Button btnClr = makeSmallBtn("Очистить", "#DC2626");
        btnClr.setOnClickListener(v -> painter.clear());
        pal.addView(btnClr);
        contentArea.addView(pal);

        addBtn("🎨 Применить нарисованный спрайт к бойцу (синхронизируется по OTA!)", "#9333EA", v -> {
            h.customSpriteBase64 = painter.exportBase64Png();
            config.saveJsonString(config.toJsonString());
            log("Спрайт сохранён в Base64 и привязан к " + h.name + "!");
        });
    }

    // ==================== TAB 2: MAP EDITOR ====================
    private void buildMapEditorTab() {
        addHeader("Редактор карт (тапай по клеткам, чтобы рисовать)");
        EditText etMapName = addInput("Название карты", config.map.name);
        CheckBox cbSym = addCheck("Зеркальная симметрия (как в Brawl Stars)", mirrorSymmetry);
        cbSym.setOnCheckedChangeListener((b, checked) -> mirrorSymmetry = checked);

        // Brush Palette
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        LinearLayout brushes = new LinearLayout(this);
        for (CustomTile ct : config.customTiles) {
            Button bb = makeSmallBtn(ct.id + ":" + ct.name, ct.colorHex);
            bb.setOnClickListener(v -> { selectedBrushTileId = ct.id; log("Выбрана кисть: " + ct.name); });
            brushes.addView(bb);
        }
        hsv.addView(brushes);
        contentArea.addView(hsv);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(config.map.cols);
        grid.setRowCount(config.map.rows);
        Button[][] cells = new Button[config.map.rows][config.map.cols];
        for (int r = 0; r < config.map.rows; r++) {
            for (int c = 0; c < config.map.cols; c++) {
                final int fr = r, fc = c;
                Button b = new Button(this);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = 46; lp.height = 46; lp.setMargins(2, 2, 2, 2);
                b.setLayoutParams(lp);
                b.setPadding(0, 0, 0, 0);
                styleMapCell(b, config.map.tiles[r][c]);
                b.setOnClickListener(v -> {
                    config.map.tiles[fr][fc] = selectedBrushTileId;
                    styleMapCell(b, selectedBrushTileId);
                    if (mirrorSymmetry) {
                        int mc = config.map.cols - 1 - fc;
                        config.map.tiles[fr][mc] = selectedBrushTileId;
                        styleMapCell(cells[fr][mc], selectedBrushTileId);
                    }
                });
                cells[r][c] = b;
                grid.addView(b);
            }
        }
        contentArea.addView(grid);

        addBtn("🎲 Сгенерировать случайную лесную карту", "#7C3AED", v -> {
            config.map.generateRandomForest();
            config.saveJsonString(config.toJsonString());
            log("Сгенерирована новая симметричная карта!");
            openTab(2);
        });
        addBtn("💾 Сохранить карту", "#16A34A", v -> {
            config.map.name = etMapName.getText().toString();
            config.saveJsonString(config.toJsonString());
            log("Карта '" + config.map.name + "' сохранена!");
        });
    }

    private void styleMapCell(Button b, int tileId) {
        CustomTile ct = config.getTileDef(tileId);
        b.setBackgroundColor(ct != null ? ct.color : Color.GRAY);
        b.setText(String.valueOf(tileId));
        b.setTextColor(Color.BLACK);
        b.setTextSize(10f);
    }

    // ==================== TAB 3: CUSTOM BLOCK / TILE CREATOR ====================
    private void buildBlockCreatorTab() {
        addHeader("Конструктор новых блоков (Лава, Лёд, Батуты, Стены)");
        for (CustomTile ct : config.customTiles) {
            TextView tv = new TextView(this);
            tv.setText("• Блок #" + ct.id + " [" + ct.name + "] | Стена:" + ct.solid + " | Урон:" + ct.damagePerSec + " | Хил:" + ct.healPerSec + " | Скор:" + ct.speedMult + "x | Прыжок:" + ct.jumpBoost);
            tv.setTextColor(Color.WHITE);
            tv.setPadding(0, 6, 0, 6);
            contentArea.addView(tv);
        }

        addHeader("➕ Создать новый тип блока");
        EditText etBName = addInput("Название блока (например: Кислота)", "Кислота");
        EditText etBColor = addInput("Цвет HEX (#A3E635)", "#A3E635");
        CheckBox cbSolid = addCheck("Твёрдый (нельзя пройти)", false);
        CheckBox cbDestr = addCheck("Разрушается ультой", true);
        CheckBox cbBush = addCheck("Кусты (скрытность)", false);
        EditText etBDmg = addInput("Урон в секунду (0 = нет)", "300");
        EditText etBHeal = addInput("Лечение в секунду (0 = нет)", "0");
        EditText etBSpd = addInput("Множитель скорости (1.0 = норма, 1.6 = лёд, 0.5 = грязь)", "0.75");
        EditText etBJump = addInput("Сила прыжка / Батут (0 = нет, 450 = сильный)", "0");

        addBtn("🧱 Добавить блок в игру и Редактор Карт", "#16A34A", v -> {
            CustomTile nt = new CustomTile();
            nt.id = config.customTiles.size();
            nt.name = etBName.getText().toString();
            nt.colorHex = etBColor.getText().toString();
            try { nt.color = Color.parseColor(nt.colorHex); } catch (Exception e) { nt.color = Color.GREEN; }
            nt.solid = cbSolid.isChecked();
            nt.destructible = cbDestr.isChecked();
            nt.bush = cbBush.isChecked();
            nt.damagePerSec = parseInt(etBDmg, 0);
            nt.healPerSec = parseInt(etBHeal, 0);
            nt.speedMult = parseFloat(etBSpd, 1.0f);
            nt.jumpBoost = parseFloat(etBJump, 0.0f);
            config.customTiles.add(nt);
            config.tileMap.put(nt.id, nt);
            config.saveJsonString(config.toJsonString());
            log("Создан новый блок #" + nt.id + " (" + nt.name + ")! Теперь его можно рисовать в Редакторе Карт.");
            openTab(3);
        });
    }

    // ==================== TAB 4: PHYSICS & ENGINE EDITOR ====================
    private void buildPhysicsTab() {
        addHeader("Редактор физики и движка (12 параметров)");
        PhysicsConfig p = config.physics;
        EditText etSpd = addInput("Глобальный множитель скорости бега", String.valueOf(p.speedMultiplier));
        EditText etPSpd = addInput("Множитель скорости снарядов", String.valueOf(p.projectileSpeedMultiplier));
        EditText etKb = addInput("Сила отбрасывания (Knockback)", String.valueOf(p.knockbackForce));
        CheckBox cbBounce = addCheck("Рикошет снарядов от стен (Wall Bounce)", p.wallBounce);
        CheckBox cbFF = addCheck("Огонь по своим (Friendly Fire)", p.friendlyFire);
        EditText etHealDel = addInput("Задержка авто-лечения (сек)", String.valueOf(p.autoHealDelaySec));
        EditText etHealPct = addInput("Скорость авто-лечения (% HP/сек)", String.valueOf(p.autoHealPercentPerSec));
        EditText etResp = addInput("Время возрождения (сек)", String.valueOf(p.respawnTimeSec));
        EditText etUltRate = addInput("Скорость зарядки ульты (множитель)", String.valueOf(p.superChargeMultiplier));
        EditText etHitbox = addInput("Масштаб хитбоксов (1.0 = норма)", String.valueOf(p.hitboxScale));
        EditText etZoom = addInput("Зум камеры (0.7..1.4)", String.valueOf(p.cameraZoom));
        EditText etFric = addInput("Трение / инерция (0.80..0.98)", String.valueOf(p.friction));

        addBtn("⚙ Применить и сохранить физику", "#0D9488", v -> {
            p.speedMultiplier = parseFloat(etSpd, 1f);
            p.projectileSpeedMultiplier = parseFloat(etPSpd, 1f);
            p.knockbackForce = parseFloat(etKb, 45f);
            p.wallBounce = cbBounce.isChecked();
            p.friendlyFire = cbFF.isChecked();
            p.autoHealDelaySec = parseFloat(etHealDel, 3.5f);
            p.autoHealPercentPerSec = parseFloat(etHealPct, 12f);
            p.respawnTimeSec = parseFloat(etResp, 4f);
            p.superChargeMultiplier = parseFloat(etUltRate, 1f);
            p.hitboxScale = parseFloat(etHitbox, 1f);
            p.cameraZoom = parseFloat(etZoom, 1f);
            p.friction = parseFloat(etFric, 0.88f);
            config.saveJsonString(config.toJsonString());
            log("Физика движка обновлена!");
        });
    }

    // ==================== TAB 5: SHOP & ECONOMY EDITOR ====================
    private void buildShopTab() {
        addHeader("Экономика, Магазин и Админ-чит валюты");
        addBtn("💰 Выдать себе +1000 Монет, +100 Самоцветов, +500 Очков Силы", "#EAB308", v -> {
            profile.coins += 1000; profile.gems += 100; profile.powerPoints += 500;
            profile.save();
            log("Начислено! Монеты: " + profile.coins + ", Самоцветы: " + profile.gems);
        });
        CheckBox cbUnlockAll = addCheck("Открыть ВСЕХ бойцов бесплатно (для тестов)", config.unlockAllHeroes);
        EditText etCoinMult = addInput("Глобальный множитель монет за бой", String.valueOf(config.coinMultiplier));
        EditText etTrophMult = addInput("Глобальный множитель кубков за бой", String.valueOf(config.trophyMultiplier));

        addBtn("💾 Сохранить экономику", "#2563EB", v -> {
            config.unlockAllHeroes = cbUnlockAll.isChecked();
            config.coinMultiplier = parseFloat(etCoinMult, 1f);
            config.trophyMultiplier = parseFloat(etTrophMult, 1f);
            config.saveJsonString(config.toJsonString());
            log("Настройки экономики сохранены!");
        });

        addHeader("➕ Добавить новый товар в Магазин");
        EditText etTitle = addInput("Название товара", "Супер-Сундук x3");
        EditText etSub = addInput("Описание", "Тройная награда!");
        EditText etType = addInput("Тип (WILD_BOX / MEGA_BOX / COINS_PACK / GEMS_PACK / POWER_POINTS)", "MEGA_BOX");
        EditText etCur = addInput("Валюта (FREE / COINS / GEMS)", "COINS");
        EditText etPrice = addInput("Цена", "250");
        EditText etAmt = addInput("Количество / множитель", "3");
        addBtn("🛒 Добавить акцию в магазин", "#16A34A", v -> {
            ShopItem si = new ShopItem();
            si.id = "offer_" + System.currentTimeMillis();
            si.title = etTitle.getText().toString();
            si.subtitle = etSub.getText().toString();
            si.type = etType.getText().toString().trim().toUpperCase();
            si.currency = etCur.getText().toString().trim().toUpperCase();
            si.price = parseInt(etPrice, 100);
            si.amount = parseInt(etAmt, 1);
            si.colorHex = "#EC4899"; si.color = Color.parseColor(si.colorHex);
            config.shop.add(0, si);
            config.saveJsonString(config.toJsonString());
            log("Акция '" + si.title + "' добавлена в магазин!");
        });
    }

    // ==================== TAB 6: REAL ONLINE & SERVER ====================
    private void buildOnlineTab() {
        addHeader("Настройка настоящего Онлайна (WebSocket)");
        CheckBox cbOnl = addCheck("Включить онлайн-мультиплеер", config.onlineEnabled);
        EditText etUrl = addInput("WebSocket URL сервера (wss://...)", config.onlineServerUrl);
        EditText etRoom = addInput("Комната по умолчанию", config.defaultRoom);
        EditText etReg = addInput("Регион (EU-EAST / RU / US)", config.region);
        EditText etBotWait = addInput("Ожидание игроков до авто-ботов (сек)", String.valueOf(config.botFillTimeoutSec));
        EditText etTick = addInput("Тикрейт отправки (Hz, 10..30)", String.valueOf(config.tickRateHz));
        EditText etInterp = addInput("Сглаживание движения (0.1..0.5)", String.valueOf(config.interpolation));

        addBtn("🌐 Сохранить настройки сервера", "#16A34A", v -> {
            config.onlineEnabled = cbOnl.isChecked();
            config.onlineServerUrl = etUrl.getText().toString().trim();
            config.defaultRoom = etRoom.getText().toString().trim().toUpperCase();
            config.region = etReg.getText().toString().trim();
            config.botFillTimeoutSec = parseInt(etBotWait, 4);
            config.tickRateHz = parseInt(etTick, 20);
            config.interpolation = parseFloat(etInterp, 0.25f);
            config.saveJsonString(config.toJsonString());
            log("Настройки онлайн-сервера сохранены!");
        });
    }

    // ==================== TAB 7: EVENTS, MODES & UI ====================
    private void buildEventsTab() {
        addHeader("Ивенты, Режимы, Ночной режим и Техработы");
        EditText etNews = addInput("Текст баннера новостей в лобби", config.news);
        EditText etMode = addInput("Режим игры (GEM_GRAB / BOUNTY)", config.gameMode);
        EditText etMod = addInput("Модификатор ивента (NONE / MADNESS_2X / SPEED_BOOST)", config.eventModifier);
        EditText etWinGems = addInput("Кристаллов для победы", String.valueOf(config.winGems));
        EditText etGemInt = addInput("Интервал спавна кристаллов (мс)", String.valueOf(config.gemSpawnIntervalMs));
        EditText etMatchSec = addInput("Длительность матча (сек)", String.valueOf(config.matchDurationSec));
        CheckBox cbNight = addCheck("🌙 Ночной режим (затемнение арены)", config.nightMode);
        CheckBox cbMaint = addCheck("🛠 Режим техработ (закрыть вход игрокам)", config.maintenanceMode);
        EditText etMaintMsg = addInput("Сообщение техработ", config.maintenanceMessage);

        addBtn("🎉 Сохранить ивенты и глобальные правила", "#9333EA", v -> {
            config.news = etNews.getText().toString();
            config.gameMode = etMode.getText().toString().trim().toUpperCase();
            config.eventModifier = etMod.getText().toString().trim().toUpperCase();
            config.winGems = parseInt(etWinGems, 10);
            config.gemSpawnIntervalMs = parseInt(etGemInt, 5000);
            config.matchDurationSec = parseInt(etMatchSec, 150);
            config.nightMode = cbNight.isChecked();
            config.maintenanceMode = cbMaint.isChecked();
            config.maintenanceMessage = etMaintMsg.getText().toString();
            config.saveJsonString(config.toJsonString());
            log("Ивенты и правила сохранены! Не забудь опубликовать OTA во вкладке GitHub.");
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            String fileName = getFileName(uri);
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096]; int n;
                while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
                log("Загружаю " + fileName + " в GitHub...");
                GitHubPublisher.pushFile(config.getRepo(), config.getToken(), fileName, bos.toByteArray(),
                        "Upload " + fileName + " via LiveOps Studio",
                        new GitHubPublisher.PublishCallback() {
                            @Override public void onSuccess(String m) { ui.post(() -> log("✅ " + m)); }
                            @Override public void onError(String e) { ui.post(() -> log("❌ " + e)); }
                        });
            } catch (Exception e) { log("❌ Ошибка: " + e.getMessage()); }
        }
    }

    private String getFileName(Uri uri) {
        String res = "asset_file";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) res = c.getString(idx);
            }
        } catch (Exception ignored) {}
        return res;
    }

    private void addHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#38BDF8"));
        tv.setTextSize(17f);
        tv.setPadding(0, 22, 0, 8);
        contentArea.addView(tv);
    }

    private EditText addInput(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor("#64748B"));
        et.setText(value);
        et.setTextColor(Color.WHITE);
        et.setBackgroundColor(Color.parseColor("#1E293B"));
        et.setPadding(18, 14, 18, 14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 5, 0, 8);
        et.setLayoutParams(lp);
        contentArea.addView(et);
        return et;
    }

    private CheckBox addCheck(String label, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(Color.WHITE);
        cb.setChecked(checked);
        contentArea.addView(cb);
        return cb;
    }

    private void addBtn(String text, String colorHex, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor(colorHex));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 8, 0, 10);
        b.setLayoutParams(lp);
        contentArea.addView(b);
    }

    private Button makeSmallBtn(String text, String colorHex) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(12f);
        try { b.setBackgroundColor(Color.parseColor(colorHex)); } catch (Exception e) { b.setBackgroundColor(Color.DKGRAY); }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(6, 4, 6, 4);
        b.setLayoutParams(lp);
        return b;
    }

    private int parseInt(EditText et, int def) {
        try { return Integer.parseInt(et.getText().toString().trim()); } catch (Exception e) { return def; }
    }
    private float parseFloat(EditText et, float def) {
        try { return Float.parseFloat(et.getText().toString().trim()); } catch (Exception e) { return def; }
    }
    private void log(String msg) {
        tvLog.setText(msg);
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
