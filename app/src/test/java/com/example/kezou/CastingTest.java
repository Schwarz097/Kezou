package com.example.kezou;

import org.junit.Test;
import static org.junit.Assert.*;

import com.example.kezou.model.*;
import com.example.kezou.calculation.Casting;

public class CastingTest {

    @Test
    public void testCongenitalCasting() {

        Divination result =
                Casting.congenitalCasting(7, 12, 25, 8);

        assertEquals(CongenitalTrigram.ZHEN,
                result.getOriginal().getUpper());

        assertEquals(CongenitalTrigram.ZHEN,
                result.getOriginal().getLower());

        assertEquals(4, result.getMovingLine());

        assertEquals(CongenitalTrigram.KAN,
                result.getMutual().getUpper());

        assertEquals(CongenitalTrigram.GEN,
                result.getMutual().getLower());

        assertEquals(CongenitalTrigram.KUN,
                result.getChanged().getUpper());

        assertEquals(CongenitalTrigram.ZHEN,
                result.getChanged().getLower());

        assertEquals(CongenitalTrigram.ZHEN,
                result.getBody());

        assertEquals(CongenitalTrigram.ZHEN,
                result.getUse());
    }

    @Test
    public void testZeroRemainder() {

        Divination result =
                Casting.congenitalCasting(1, 1, 6, 4);

        assertEquals(CongenitalTrigram.KUN,
                result.getOriginal().getUpper());

        assertEquals(CongenitalTrigram.ZHEN,
                result.getOriginal().getLower());

        assertEquals(6, result.getMovingLine());
    }
}