package com.example.kezou.desktop;

import com.example.kezou.model.Hex;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

public class HexTextLookup {

    private final Properties data = new Properties();

    public HexTextLookup() throws IOException {
        try (InputStream input = getClass().getResourceAsStream("/hex-text.properties")) {
            if (input == null) {
                throw new IOException("Hexagram text unavailable");
            }
            data.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
    }

    private String get(Hex hex, boolean english, String field) {
        String key = english
                ? "en." + hex.getUpper().name() + "_" + hex.getLower().name()
                : "zh." + hex.getOrder();

        String text = data.getProperty(key + "." + field);

        if (text == null) {
            throw new IllegalStateException("Missing hexagram text: " + key + "." + field);
        }

        return text;
    }

    public String getName(Hex hex, boolean english) {
        return get(hex, english, "name");
    }

    public String getJudgment(Hex hex, boolean english) {
        return get(hex, english, "judgment");
    }

    public String getLine(Hex hex, int movingLine, boolean english) {
        return get(hex, english, "line." + movingLine);
    }
}
