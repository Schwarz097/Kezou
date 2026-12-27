package com.example.kezou.lookup;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.icu.text.Transliterator;
import android.os.Build;

import com.example.kezou.model.City;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CityLookup implements AutoCloseable {

    private final SQLiteDatabase database;

    public CityLookup(Context context) throws IOException {
        File file = context.getDatabasePath("cities.db");

        if (!file.exists()) {
            copyDatabase(context, file);
        }

        database = SQLiteDatabase.openDatabase(
                file.getAbsolutePath(),
                null,
                SQLiteDatabase.OPEN_READONLY
                        | SQLiteDatabase.NO_LOCALIZED_COLLATORS
        );
    }

    private void copyDatabase(Context context, File file)
            throws IOException {

        File directory = file.getParentFile();

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Cannot create database directory");
        }

        File temporary = File.createTempFile(
                "cities", ".db", directory
        );

        try {
            try (InputStream input =
                         context.getAssets().open("cities.db");
                 FileOutputStream output =
                         new FileOutputStream(temporary)) {

                byte[] buffer = new byte[8192];
                int length;

                while ((length = input.read(buffer)) != -1) {
                    output.write(buffer, 0, length);
                }
            }

            if (!temporary.renameTo(file)) {
                throw new IOException("Cannot install city database");
            }
        } finally {
            temporary.delete();
        }
    }

    public List<City> search(String query, int limit) {
        List<City> results = new ArrayList<>();

        if (query == null || limit <= 0) {
            return results;
        }

        String key = Normalizer.normalize(
                query, Normalizer.Form.NFKC
        ).toLowerCase(Locale.ROOT).trim();

        if (key.isEmpty()) {
            return results;
        }

        String upperBound =
                key + new String(Character.toChars(0x10FFFF));

        String sql =
                "WITH matches AS ("
                        + "SELECT city_id, "
                        + "MIN(CASE WHEN name_key = ? THEN 0 ELSE 1 END) AS rank "
                        + "FROM city_names "
                        + "WHERE name_key >= ? AND name_key < ? "
                        + "GROUP BY city_id"
                        + ") "
                        + "SELECT c.id, c.name, c.country, c.admin1, "
                        + "c.latitude, c.longitude, c.population, c.aliases, c.admin1_code "
                        + "FROM matches m "
                        + "JOIN cities c ON c.id = m.city_id "
                        + "ORDER BY m.rank, c.population DESC, c.name, c.id "
                        + "LIMIT ?";

        try (Cursor cursor = database.rawQuery(
                sql,
                new String[]{
                        key,
                        key,
                        upperBound,
                        String.valueOf(limit)
                })) {

            while (cursor.moveToNext()) {
                results.add(new City(
                        cursor.getInt(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getDouble(4),
                        cursor.getDouble(5),
                        cursor.getLong(6),
                        findChineseName(cursor.getString(1), cursor.getString(7)),
                        findChineseAdmin1(cursor.getString(2), cursor.getString(8))
                ));
            }
        }

        return results;
    }

    private boolean isHanName(String name) {
        boolean containsHan = false;

        for (int i = 0; i < name.length();) {
            int codePoint = name.codePointAt(i);
            if (Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN) {
                containsHan = true;
            } else if (codePoint != '·' && codePoint != '・') {
                return false;
            }
            i += Character.charCount(codePoint);
        }

        return containsHan;
    }

    private String findChineseName(String name, String aliases) {
        if (isHanName(name)) {
            return simplify(name);
        }

        String best = "";
        int bestScore = Integer.MAX_VALUE;

        if (aliases != null) {
            for (String alias : aliases.split(",")) {
                String candidate = alias.trim();
                if (!isHanName(candidate)) {
                    continue;
                }

                int length = candidate.codePointCount(0, candidate.length());
                int score = length == 1 ? 100 : length;

                if (score < bestScore) {
                    best = candidate;
                    bestScore = score;
                }
            }
        }

        return best.isEmpty() ? "" : simplify(best);
    }

    private String simplify(String name) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                return Transliterator.getInstance("Traditional-Simplified")
                        .transliterate(name);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return name;
    }

    private String findChineseAdmin1(String country, String code) {
        switch (country + "." + code) {
            case "CN.01": return "安徽";
            case "CN.02": return "浙江";
            case "CN.03": return "江西";
            case "CN.04": return "江苏";
            case "CN.05": return "吉林";
            case "CN.06": return "青海";
            case "CN.07": return "福建";
            case "CN.08": return "黑龙江";
            case "CN.09": return "河南";
            case "CN.10": return "河北";
            case "CN.11": return "湖南";
            case "CN.12": return "湖北";
            case "CN.13": return "新疆";
            case "CN.14": return "西藏";
            case "CN.15": return "甘肃";
            case "CN.16": return "广西";
            case "CN.18": return "贵州";
            case "CN.19": return "辽宁";
            case "CN.20": return "内蒙古";
            case "CN.21": return "宁夏";
            case "CN.22": return "北京";
            case "CN.23": return "上海";
            case "CN.24": return "山西";
            case "CN.25": return "山东";
            case "CN.26": return "陕西";
            case "CN.28": return "天津";
            case "CN.29": return "云南";
            case "CN.30": return "广东";
            case "CN.31": return "海南";
            case "CN.32": return "四川";
            case "CN.33": return "重庆";
            case "CA.01": return "阿尔伯塔";
            case "CA.02": return "不列颠哥伦比亚";
            case "CA.03": return "曼尼托巴";
            case "CA.04": return "新不伦瑞克";
            case "CA.05": return "纽芬兰与拉布拉多";
            case "CA.07": return "新斯科舍";
            case "CA.08": return "安大略";
            case "CA.09": return "爱德华王子岛";
            case "CA.10": return "魁北克";
            case "CA.11": return "萨斯喀彻温";
            case "CA.12": return "育空";
            case "CA.13": return "西北地区";
            case "CA.14": return "努纳武特";
            case "GB.ENG": return "英格兰";
            case "GB.NIR": return "北爱尔兰";
            case "GB.SCT": return "苏格兰";
            case "GB.WLS": return "威尔士";
            case "AU.01": return "澳大利亚首都领地";
            case "AU.02": return "新南威尔士";
            case "AU.03": return "北领地";
            case "AU.04": return "昆士兰";
            case "AU.05": return "南澳大利亚";
            case "AU.06": return "塔斯马尼亚";
            case "AU.07": return "维多利亚";
            case "AU.08": return "西澳大利亚";
            default: return "";
        }
    }

    @Override
    public void close() {
        database.close();
    }
}