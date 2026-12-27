package com.example.kezou.lookup;

import android.content.Context;

import com.example.kezou.model.Hex;

import org.json.JSONObject;
import org.json.JSONException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class HexLookup {

    private final JSONObject data;

    public HexLookup(Context context) throws IOException, JSONException {
        StringBuilder content = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        context.getAssets().open("hexagrams.json"),
                        StandardCharsets.UTF_8))) {

            String line;

            while ((line = reader.readLine()) != null) {
                content.append(line);
            }
        }

        this.data = new JSONObject(content.toString());
    }

    private JSONObject getHex(Hex hex) throws JSONException {
        return data.getJSONObject(String.valueOf(hex.getOrder()));
    }

    public String getName(Hex hex) throws JSONException {
        return getHex(hex).getString("name");
    }

    public String getJudgment(Hex hex) throws JSONException {
        return getHex(hex).getString("judgment");
    }

    public String getLine(Hex hex, int position) throws JSONException {
        return getHex(hex).getJSONArray("lines").getString(position - 1);
    }

    public String getSpecialLine(Hex hex) throws JSONException {
        return getHex(hex).optString("specialLine");
    }
}