package com.example.kezou;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.kezou.calculation.Casting;
import com.example.kezou.direction.Compass;
import com.example.kezou.direction.Locator;
import com.example.kezou.direction.Projection;
import com.example.kezou.lookup.CityLookup;
import com.example.kezou.lookup.HexLookup;
import com.example.kezou.lookup.HexTranslation;
import com.example.kezou.model.AcquiredTrigram;
import com.example.kezou.model.City;
import com.example.kezou.model.CongenitalTrigram;
import com.example.kezou.model.Divination;
import com.example.kezou.model.Hex;
import com.example.kezou.model.YinYang;
import com.example.kezou.view.CompassView;

import org.json.JSONException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final int HOME = 0;
    private static final int ACQUIRED = 1;
    private static final int RESULT = 2;

    private static final int INK = Color.rgb(56, 37, 30);
    private static final int MOVING_LINE = Color.rgb(151, 57, 40);
    private static final int PALE_TEXT = Color.rgb(227, 208, 177);
    private static final int PAPER = Color.rgb(205, 184, 154);
    private static final int COVER = Color.rgb(185, 161, 132);

    private HexLookup lookup;
    private HexTranslation translation;
    private Compass compass;
    private Locator locator;

    private Location location;
    private double magneticAzimuth = Double.NaN;
    private City targetCity;

    private int page = HOME;
    private int resultOrigin = HOME;

    private boolean remote;
    private boolean started;
    private boolean compassRunning;
    private boolean locatorRunning;
    private boolean fillingCity;

    private int locationStatus;
    private boolean english;
    private Context languageContext;

    private View homePage;
    private ScrollView acquiredPage;
    private ScrollView resultPage;

    private CompassView compassView;

    private Button nearButton;
    private Button farButton;
    private Button locationButton;
    private Button acquiredButton;

    private View remotePanel;
    private EditText citySearch;
    private LinearLayout cityResults;
    private TextView statusText;

    private LinearLayout originalHex;
    private LinearLayout mutualHex;
    private LinearLayout changedHex;
    private TextView resultText;

    private final ExecutorService searchExecutor =
            Executors.newSingleThreadExecutor();

    private final Handler searchHandler =
            new Handler(Looper.getMainLooper());

    private int searchVersion;

    private OnBackPressedCallback backCallback;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    permissions -> {
                        if (page != ACQUIRED || !remote) {
                            return;
                        }

                        if (hasLocationPermission()) {
                            startLocator();
                        } else {
                            locationStatus = R.string.ui_location_denied;
                        }

                        updateCompass();
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(true);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {
                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());

                    Insets ime = insets.getInsets(
                            WindowInsetsCompat.Type.ime());

                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            Math.max(systemBars.bottom, ime.bottom)
                    );

                    return insets;
                });

        homePage = findViewById(R.id.homePage);
        acquiredPage = findViewById(R.id.acquiredPage);
        resultPage = findViewById(R.id.resultPage);

        compassView = findViewById(R.id.compassView);

        Button castButton = findViewById(R.id.castButton);
        Button openAcquiredButton = findViewById(R.id.openAcquiredButton);
        Button acquiredBackButton = findViewById(R.id.acquiredBackButton);
        Button resultBackButton = findViewById(R.id.resultBackButton);

        nearButton = findViewById(R.id.nearButton);
        farButton = findViewById(R.id.farButton);
        locationButton = findViewById(R.id.locationButton);
        acquiredButton = findViewById(R.id.acquiredButton);

        remotePanel = findViewById(R.id.remotePanel);
        citySearch = findViewById(R.id.citySearch);
        cityResults = findViewById(R.id.cityResults);
        statusText = findViewById(R.id.statusText);

        originalHex = findViewById(R.id.originalHex);
        mutualHex = findViewById(R.id.mutualHex);
        changedHex = findViewById(R.id.changedHex);
        resultText = findViewById(R.id.resultText);

        Button languageButton = findViewById(R.id.languageButton);
        english = getPreferences(MODE_PRIVATE).getBoolean("english", false);
        applyLanguage();

        languageButton.setOnClickListener(v -> {
            english = !english;
            getPreferences(MODE_PRIVATE).edit().putBoolean("english", english).apply();
            applyLanguage();
        });

        compass = new Compass(this, azimuth -> {
            if (inAcquiredFlow() && started) {
                magneticAzimuth = azimuth;

                if (page == ACQUIRED) {
                    updateCompass();
                }
            }
        });

        locator = new Locator(this, position -> {
            if (inAcquiredFlow() && remote && started) {
                location = position;
                locationStatus = 0;

                if (page == ACQUIRED) {
                    updateCompass();
                }
            }
        });

        try {
            lookup = new HexLookup(this);
        } catch (IOException | JSONException e) {
            castButton.setEnabled(false);
            Toast.makeText(this, e.toString(), Toast.LENGTH_LONG).show();
        }

        castButton.setOnClickListener(v -> cast());
        openAcquiredButton.setOnClickListener(v -> showPage(ACQUIRED));
        acquiredBackButton.setOnClickListener(v -> goBack());
        resultBackButton.setOnClickListener(v -> goBack());

        nearButton.setOnClickListener(v -> setRemote(false));
        farButton.setOnClickListener(v -> {
            setRemote(true);

            if (!hasLocationPermission()) {
                requestLocation();
            }
        });

        locationButton.setOnClickListener(v -> requestLocation());
        acquiredButton.setOnClickListener(v -> acquiredCast());

        backCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        };

        getOnBackPressedDispatcher().addCallback(this, backCallback);

        initCitySearch();
        setRemote(false);
        showPage(HOME);
    }

    private void applyLanguage() {
        Configuration configuration = new Configuration(getResources().getConfiguration());
        configuration.setLocale(english ? Locale.ENGLISH : Locale.SIMPLIFIED_CHINESE);
        languageContext = createConfigurationContext(configuration);

        setLabel(R.id.castButton, R.string.ui_time_cast);
        setLabel(R.id.openAcquiredButton, R.string.ui_acquired_cast);
        setLabel(R.id.acquiredBackButton, R.string.ui_back);
        setLabel(R.id.resultBackButton, R.string.ui_back);
        setLabel(R.id.farButton, R.string.ui_far);
        setLabel(R.id.nearButton, R.string.ui_near);
        setLabel(R.id.locationButton, R.string.ui_location);
        setLabel(R.id.acquiredButton, R.string.ui_cast);
        setLabel(R.id.languageButton, R.string.ui_switch_language);

        findViewById(R.id.languageButton).setContentDescription(
                ui(R.string.ui_switch_language_description));
        citySearch.setHint(ui(R.string.ui_search_city));
        compassView.setEnglish(english);
    }

    private String ui(int id, Object... args) {
        return args.length == 0 ? languageContext.getString(id)
                : languageContext.getString(id, args);
    }

    private void setLabel(int viewId, int textId) {
        TextView view = findViewById(viewId);
        view.setText(ui(textId));
    }

    private String relationText(String relation) {
        switch (relation) {
            case "体用比和":
                return ui(R.string.ui_same_element);
            case "体生用":
                return ui(R.string.ui_body_generates);
            case "用生体":
                return ui(R.string.ui_use_generates);
            case "体克用":
                return ui(R.string.ui_body_overcomes);
            case "用克体":
                return ui(R.string.ui_use_overcomes);
            default:
                return relation;
        }
    }

    private String relationHint(String relation) {
        switch (relation) {
            case "体用比和":
                return ui(R.string.ui_same_element_hint);
            case "体生用":
                return ui(R.string.ui_body_generates_hint);
            case "用生体":
                return ui(R.string.ui_use_generates_hint);
            case "体克用":
                return ui(R.string.ui_body_overcomes_hint);
            case "用克体":
                return ui(R.string.ui_use_overcomes_hint);
            default:
                return "";
        }
    }

    private String trigramName(AcquiredTrigram trigram) {
        if (!english) {
            return trigram.getActrul();
        }

        switch (trigram) {
            case QIAN:
                return "乾 · Qián (Heaven)";
            case DUI:
                return "兑 · Duì (Lake)";
            case LI:
                return "离 · Lí (Fire)";
            case ZHEN:
                return "震 · Zhèn (Thunder)";
            case XUN:
                return "巽 · Xùn (Wind)";
            case KAN:
                return "坎 · Kǎn (Water)";
            case GEN:
                return "艮 · Gèn (Mountain)";
            case KUN:
                return "坤 · Kūn (Earth)";
            default:
                return trigram.getActrul();
        }
    }

    private boolean inAcquiredFlow() {
        return page == ACQUIRED || (page == RESULT && resultOrigin == ACQUIRED);
    }

    private void showPage(int next) {
        if (page == ACQUIRED && next != ACQUIRED) {
            hideKeyboard();
            cancelSearch();
        }

        if (next == HOME) {
            stopSensors();
        }

        page = next;
        findViewById(R.id.main).setBackgroundColor(page == HOME ? COVER : PAPER);

        homePage.setVisibility(page == HOME ? View.VISIBLE : View.GONE);
        acquiredPage.setVisibility(page == ACQUIRED ? View.VISIBLE : View.GONE);
        resultPage.setVisibility(page == RESULT ? View.VISIBLE : View.GONE);

        backCallback.setEnabled(page != HOME);

        if (page == ACQUIRED) {
            startCompass();

            if (remote && hasLocationPermission()) {
                startLocator();
            }

            if (remote && targetCity == null
                    && !citySearch.getText().toString().trim().isEmpty()) {
                scheduleSearch(citySearch.getText().toString().trim());
            }

            updateCompass();
        }

        if (page == RESULT) {
            resultPage.post(() -> resultPage.scrollTo(0, 0));
        }
    }

    private void goBack() {
        if (page == RESULT) {
            showPage(resultOrigin);
        } else if (page == ACQUIRED) {
            showPage(HOME);
        }
    }

    private void setRemote(boolean remote) {
        this.remote = remote;

        compassView.setLowerLocked(remote);

        remotePanel.setVisibility(remote ? View.VISIBLE : View.GONE);

        nearButton.setTextColor(remote ? INK : PALE_TEXT);
        farButton.setTextColor(remote ? PALE_TEXT : INK);

        nearButton.setSelected(!remote);
        farButton.setSelected(remote);

        if (remote) {
            if (page == ACQUIRED && hasLocationPermission()) {
                startLocator();
            }

            if (page == ACQUIRED && targetCity == null) {
                scheduleSearch(citySearch.getText().toString().trim());
            }
        } else {
            hideKeyboard();
            cancelSearch();
            stopLocator();
        }

        updateCompass();
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocation() {
        if (page != ACQUIRED || !remote) {
            return;
        }

        if (hasLocationPermission()) {
            startLocator();
            updateCompass();
        } else {
            permissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void startCompass() {
        if (!started || !inAcquiredFlow() || compassRunning) {
            return;
        }

        compassRunning = compass.start();
    }

    private void startLocator() {
        if (!started || !inAcquiredFlow() || !remote || locatorRunning
                || !hasLocationPermission()) {
            return;
        }

        locationStatus = R.string.ui_location_requesting;

        try {
            locatorRunning = locator.start();

            if (!locatorRunning) {
                locationStatus = R.string.ui_location_unavailable;
            }
        } catch (SecurityException e) {
            locationStatus = R.string.ui_location_denied;
        }
    }

    private void stopLocator() {
        if (locatorRunning) {
            locator.stop();
            locatorRunning = false;
        }

        location = null;
        locationStatus = 0;
    }

    private void stopSensors() {
        if (compassRunning) {
            compass.stop();
            compassRunning = false;
        }

        stopLocator();
        magneticAzimuth = Double.NaN;
    }

    private void updateCompass() {
        double heading = magneticAzimuth;

        if (Double.isFinite(heading)) {
            if (remote && location != null) {
                heading = Compass.toTrueAzimuth(
                        magneticAzimuth,
                        location.getLatitude(),
                        location.getLongitude()
                );
            }

            compassView.setHeading(heading);
        }

        String status = "";
        boolean ready = lookup != null;

        if (lookup == null) {
            status = ui(R.string.ui_no_hex_data);
        } else if (remote) {
            if (location == null) {
                ready = false;
                status = !hasLocationPermission()
                        ? ui(R.string.ui_location_permission)
                        : ui(locationStatus == 0 ? R.string.ui_location_needed : locationStatus);
            } else if (!Double.isFinite(heading)) {
                ready = false;
                status = ui(compassRunning ? R.string.ui_heading_loading : R.string.ui_heading_unavailable);
            } else if (targetCity == null) {
                ready = false;
                status = ui(R.string.ui_city_needed);
            } else {
                try {
                    double azimuth = Projection.getAzimuth(
                            location.getLatitude(),
                            location.getLongitude(),
                            targetCity.getLatitude(),
                            targetCity.getLongitude()
                    );

                    double relativeAzimuth = Projection.getRelativeAzimuth(
                            azimuth, heading);

                    AcquiredTrigram direction =
                            AcquiredTrigram.fromAzimuth(relativeAzimuth);

                    if (compassView.getLowerTrigram() != direction) {
                        compassView.setLowerTrigram(direction);
                    }

                    status = ui(R.string.ui_angle_status, azimuth, relativeAzimuth);
                } catch (IllegalArgumentException e) {
                    ready = false;
                    status = e.getMessage() == null ? ui(R.string.ui_angle_failed) : e.getMessage();
                }
            }
        } else if (page == ACQUIRED && started && !compassRunning) {
            status = ui(R.string.ui_heading_unavailable);
        }

        locationButton.setVisibility(location == null ? View.VISIBLE : View.GONE);

        if (!status.contentEquals(statusText.getText())) {
            statusText.setText(status);
        }

        statusText.setVisibility(status.isEmpty() ? View.GONE : View.VISIBLE);
        acquiredButton.setEnabled(ready);

        acquiredButton.setAlpha(ready ? 1f : 0.5f);
    }

    private void cast() {
        if (lookup == null) {
            return;
        }

        LocalDateTime time = LocalDateTime.now();

        Divination result = Casting.congenitalCasting(
                time.getYear(),
                time.getMonthValue(),
                time.getDayOfMonth(),
                time.getHour()
        );

        resultOrigin = HOME;
        showResult(result, time, "");
    }

    private void acquiredCast() {
        if (lookup == null) {
            return;
        }

        LocalDateTime time = LocalDateTime.now();

        CongenitalTrigram upper = compassView.getUpperTrigram();
        AcquiredTrigram direction;
        String details;

        if (remote) {
            Location position = location;
            City city = targetCity;
            double headingSnapshot = magneticAzimuth;

            if (position == null || city == null
                    || !Double.isFinite(headingSnapshot)) {
                updateCompass();
                return;
            }

            try {
                double fromLat = position.getLatitude();
                double fromLon = position.getLongitude();

                double azimuth = Projection.getAzimuth(
                        fromLat, fromLon,
                        city.getLatitude(), city.getLongitude()
                );

                double heading = Compass.toTrueAzimuth(
                        headingSnapshot, fromLat, fromLon);

                double relativeAzimuth = Projection.getRelativeAzimuth(
                        azimuth, heading);

                direction = AcquiredTrigram.fromAzimuth(relativeAzimuth);
                compassView.setLowerTrigram(direction);

                details = ui(R.string.ui_far) + "\n" + city.getDisplayName(english) + "\n\n"
                        + ui(R.string.ui_angle_details, azimuth, heading, relativeAzimuth)
                        + "\n";
            } catch (IllegalArgumentException e) {
                updateCompass();
                return;
            }
        } else {
            direction = compassView.getLowerTrigram();
            details = ui(R.string.ui_near) + "\n";
        }

        details += ui(R.string.ui_upper, trigramName(AcquiredTrigram.valueOf(upper.name())))
                + "\n" + ui(R.string.ui_lower, trigramName(direction)) + "\n";

        Divination result = Casting.acquiredCasting(
                upper,
                direction.toCongenital(),
                time.getHour()
        );

        resultOrigin = ACQUIRED;
        showResult(result, time, details);
    }

    private void showResult(
            Divination result,
            LocalDateTime time,
            String details) {

        try {
            Hex original = result.getOriginal();
            Hex mutual = result.getMutual();
            Hex changed = result.getChanged();

            String originalName = lookup.getName(original);
            String mutualName = lookup.getName(mutual);
            String changedName = lookup.getName(changed);

            String originalTranslation = "";
            String mutualTranslation = "";
            String changedTranslation = "";
            String judgment = lookup.getJudgment(original);
            String lineText = lookup.getLine(original, result.getMovingLine());
            String credit = "";

            if (english) {
                try {
                    if (translation == null) {
                        translation = new HexTranslation(this);
                    }

                    String originalEnglish = translation.getName(original);
                    String mutualEnglish = translation.getName(mutual);
                    String changedEnglish = translation.getName(changed);
                    String judgmentEnglish = translation.getJudgment(original);
                    String lineEnglish = translation.getLine(original, result.getMovingLine());

                    originalTranslation = originalEnglish;
                    mutualTranslation = mutualEnglish;
                    changedTranslation = changedEnglish;
                    judgment += "\n\n" + judgmentEnglish;
                    lineText += "\n\n" + lineEnglish;
                    credit = "\n\n" + ui(R.string.ui_translation_credit);
                } catch (IOException | JSONException e) {
                    credit = "\n\n" + ui(R.string.ui_translation_unavailable);
                }
            }

            String relation = result.getRelation();
            String hint = relationHint(relation);

            String text =
                    time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                            + "\n\n" + details
                            + (details.isEmpty() ? "" : "\n")
                            + ui(R.string.ui_moving_line, result.getMovingLine())
                            + "\n" + ui(R.string.ui_relation, relationText(relation))
                            + (hint.isEmpty() ? "" : "\n" + ui(R.string.ui_relation_hint, hint))
                            + "\n\n" + ui(R.string.ui_judgment) + "\n" + judgment
                            + "\n\n" + ui(R.string.ui_line_text) + "\n" + lineText
                            + credit;

            drawHex(originalHex, original,
                    ui(R.string.ui_original), originalName, originalTranslation,
                    result.getMovingLine());

            drawHex(mutualHex, mutual,
                    ui(R.string.ui_mutual), mutualName, mutualTranslation, 0);

            drawHex(changedHex, changed,
                    ui(R.string.ui_changed), changedName, changedTranslation, 0);

            resultText.setText(text);

        } catch (JSONException e) {
            originalHex.removeAllViews();
            mutualHex.removeAllViews();
            changedHex.removeAllViews();
            resultText.setText(e.toString());
        }

        showPage(RESULT);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void drawHex(
            LinearLayout panel,
            Hex hex,
            String label,
            String name,
            String translatedName,
            int movingLine) {

        panel.removeAllViews();

        TextView title = new TextView(this);
        title.setText(label);
        title.setTextColor(INK);
        title.setTextSize(15);
        title.setGravity(Gravity.CENTER);

        panel.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        for (int i = 6; i >= 1; i--) {

            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);

            LinearLayout.LayoutParams lineParams =
                    new LinearLayout.LayoutParams(dp(54), dp(4));
            lineParams.gravity = Gravity.CENTER_HORIZONTAL;
            lineParams.topMargin = dp(i == 6 ? 12 : 6);

            panel.addView(line, lineParams);

            int color = i == movingLine ? MOVING_LINE : INK;

            View first = new View(this);
            first.setBackgroundColor(color);

            line.addView(first, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1));

            if (hex.getLine(i) == YinYang.YIN) {
                View gap = new View(this);
                line.addView(gap, new LinearLayout.LayoutParams(
                        dp(7), LinearLayout.LayoutParams.MATCH_PARENT));

                View second = new View(this);
                second.setBackgroundColor(color);

                line.addView(second, new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
            }
        }

        TextView nameText = new TextView(this);
        nameText.setText(name);
        nameText.setTextColor(INK);
        nameText.setTextSize(16);
        nameText.setGravity(Gravity.CENTER);

        LinearLayout.LayoutParams nameParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        nameParams.topMargin = dp(12);

        panel.addView(nameText, nameParams);

        if (!translatedName.isEmpty()) {
            TextView translatedText = new TextView(this);
            translatedText.setText(translatedName);
            translatedText.setTextColor(INK);
            translatedText.setTextSize(12);
            translatedText.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);

            LinearLayout.LayoutParams translatedParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT);
            translatedParams.topMargin = dp(4);
            panel.addView(translatedText, translatedParams);
        }
    }

    private void initCitySearch() {
        citySearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {

                if (fillingCity) {
                    return;
                }

                targetCity = null;
                updateCompass();

                if (remote && page == ACQUIRED) {
                    scheduleSearch(s.toString().trim());
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void cancelSearch() {
        searchVersion++;
        searchHandler.removeCallbacksAndMessages(null);

        if (cityResults != null) {
            cityResults.removeAllViews();
        }
    }

    private void scheduleSearch(String query) {
        cancelSearch();

        if (query.isEmpty()) {
            return;
        }

        int version = searchVersion;

        searchHandler.postDelayed(() -> {
            searchExecutor.execute(() -> {
                try (CityLookup cityLookup =
                             new CityLookup(getApplicationContext())) {

                    List<City> results = cityLookup.search(query, 5);

                    runOnUiThread(() -> {
                        if (isDestroyed() || version != searchVersion
                                || page != ACQUIRED || !remote) {
                            return;
                        }

                        cityResults.removeAllViews();

                        if (results.isEmpty()) {
                            TextView empty = new TextView(this);
                            empty.setText(ui(R.string.ui_no_city));
                            empty.setTextColor(INK);
                            cityResults.addView(empty);
                        }

                        for (City city : results) {
                            AppCompatButton button = new AppCompatButton(this);
                            button.setText(city.getDisplayName(english));
                            button.setAllCaps(false);
                            button.setBackgroundResource(R.drawable.kezou_mode);
                            button.setBackgroundTintList(null);
                            button.setSupportBackgroundTintList(null);
                            button.setStateListAnimator(null);
                            button.setTextColor(INK);

                            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT);
                            params.topMargin = dp(4);
                            button.setLayoutParams(params);

                            button.setOnClickListener(v -> selectCity(city));

                            cityResults.addView(button);
                        }
                    });

                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (!isDestroyed() && version == searchVersion
                                && page == ACQUIRED && remote) {
                            Toast.makeText(this, e.toString(), Toast.LENGTH_SHORT)
                                    .show();
                        }
                    });
                }
            });
        }, 250);
    }

    private void selectCity(City city) {
        cancelSearch();

        targetCity = city;

        fillingCity = true;
        citySearch.setText(city.getDisplayName(english));
        citySearch.setSelection(citySearch.length());
        fillingCity = false;

        hideKeyboard();
        citySearch.clearFocus();

        updateCompass();
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();

        if (focus != null) {
            InputMethodManager manager = (InputMethodManager)
                    getSystemService(Context.INPUT_METHOD_SERVICE);

            if (manager != null) {
                manager.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;

        if (inAcquiredFlow()) {
            startCompass();

            if (remote && hasLocationPermission()) {
                startLocator();
            }
        }

        if (page == ACQUIRED) {
            if (remote && targetCity == null
                    && !citySearch.getText().toString().trim().isEmpty()) {
                scheduleSearch(citySearch.getText().toString().trim());
            }

            updateCompass();
        }
    }

    @Override
    protected void onStop() {
        started = false;
        cancelSearch();
        stopSensors();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        cancelSearch();
        searchExecutor.shutdownNow();
        super.onDestroy();
    }
}
