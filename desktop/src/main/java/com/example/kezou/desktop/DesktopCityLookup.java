package com.example.kezou.desktop;

import com.example.kezou.model.City;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.*;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DesktopCityLookup implements AutoCloseable {

    private final Path file;
    private final Connection database;

    public DesktopCityLookup() throws IOException, SQLException {
        file = Files.createTempFile("kezou-cities-", ".db");
        file.toFile().deleteOnExit();

        try (InputStream input = getClass().getResourceAsStream("/cities.db")) {
            if (input == null) {
                throw new IOException("cities.db unavailable");
            }
            Files.copy(input, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Files.deleteIfExists(file);
            throw e;
        }

        Connection connection = null;
        try {
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA query_only=ON");
            }
        } catch (SQLException e) {
            if (connection != null) {
                connection.close();
            }
            Files.deleteIfExists(file);
            throw e;
        }
        database = connection;
    }

    public synchronized List<City> search(String query, int limit) throws SQLException {
        List<City> results = new ArrayList<>();

        if (query == null || limit <= 0) {
            return results;
        }

        String key = Normalizer.normalize(query, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).trim();

        if (key.isEmpty()) {
            return results;
        }

        String sql = "WITH matches AS ("
                + "SELECT city_id, MIN(CASE WHEN name_key = ? THEN 0 ELSE 1 END) AS rank "
                + "FROM city_names WHERE name_key >= ? AND name_key < ? GROUP BY city_id) "
                + "SELECT c.id, c.name, c.country, c.admin1, c.latitude, c.longitude, "
                + "c.population, c.aliases, c.admin1_code FROM matches m "
                + "JOIN cities c ON c.id = m.city_id "
                + "ORDER BY m.rank, c.population DESC, c.name, c.id LIMIT ?";

        try (PreparedStatement statement = database.prepareStatement(sql)) {
            statement.setString(1, key);
            statement.setString(2, key);
            statement.setString(3, key + new String(Character.toChars(0x10FFFF)));
            statement.setInt(4, limit);

            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    results.add(readCity(rows));
                }
            }
        }

        return results;
    }

    public synchronized City findById(int id) throws SQLException {
        String sql = "SELECT id, name, country, admin1, latitude, longitude, "
                + "population, aliases, admin1_code FROM cities WHERE id = ?";

        try (PreparedStatement statement = database.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? readCity(rows) : null;
            }
        }
    }

    private City readCity(ResultSet row) throws SQLException {
        return new City(row.getInt(1), row.getString(2), row.getString(3),
                row.getString(4), row.getDouble(5), row.getDouble(6), row.getLong(7),
                findChineseName(row.getString(2), row.getString(8)),
                findChineseAdmin1(row.getString(3), row.getString(9)));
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
            return name;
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

        return best;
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
    public synchronized void close() throws IOException, SQLException {
        try {
            database.close();
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
