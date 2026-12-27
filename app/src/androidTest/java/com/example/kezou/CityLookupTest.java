package com.example.kezou;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.kezou.lookup.CityLookup;
import com.example.kezou.model.City;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CityLookupTest {

    @Test
    public void testSearch() throws IOException {
        try (CityLookup lookup = new CityLookup(
                InstrumentationRegistry.getInstrumentation()
                        .getTargetContext())) {

            List<City> results = lookup.search("多伦多", 10);

            assertFalse(results.isEmpty());

            City city = results.get(0);

            assertEquals("Toronto", city.getName());
            assertEquals("CA", city.getCountry());
            assertEquals(43.65333, city.getLatitude(), 0.00001);
            assertEquals(-79.38389, city.getLongitude(), 0.00001);
        }
    }

    @Test
    public void testSameName() throws IOException {
        try (CityLookup lookup = new CityLookup(
                InstrumentationRegistry.getInstrumentation()
                        .getTargetContext())) {

            List<City> results = lookup.search("London", 20);

            assertTrue(results.stream().anyMatch(
                    city -> city.getCountry().equals("GB")
            ));

            assertTrue(results.stream().anyMatch(
                    city -> city.getCountry().equals("CA")
            ));
        }
    }
}