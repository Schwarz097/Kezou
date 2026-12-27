package com.example.kezou.lookup;

import android.content.Context;

import com.example.kezou.model.Hex;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class HexTranslation {

    private final JSONObject hexagrams;

    public HexTranslation(Context context) throws IOException, JSONException {
        try (InputStream input = context.getAssets().open("hexagrams_en.json");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int length;
            while ((length = input.read(buffer)) != -1) {
                output.write(buffer, 0, length);
            }
            hexagrams = new JSONObject(
                    new String(output.toByteArray(), StandardCharsets.UTF_8))
                    .getJSONObject("hexagrams");
        }
    }

    private JSONObject get(Hex hex) throws JSONException {
        String key = hex.getUpper().name() + "_" + hex.getLower().name();
        return hexagrams.getJSONObject(key);
    }

    public String getName(Hex hex) throws JSONException {
        JSONObject entry = get(hex);
        return entry.getString("pinyin") + "\n(" + entry.getString("meaning") + ")";
    }

    public String getJudgment(Hex hex) throws JSONException {
        return get(hex).getString("judgment");
    }

    public String getLine(Hex hex, int movingLine) throws JSONException {
        if (movingLine < 1 || movingLine > 6) {
            throw new IllegalArgumentException("Invalid moving line");
        }

        return get(hex).getJSONArray("lines").getString(movingLine - 1);
    }
}
