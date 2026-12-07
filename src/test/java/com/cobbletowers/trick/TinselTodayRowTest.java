package com.cobbletowers.trick;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The intermission tracker's "Tinsel today" line: the count out of the daily cap, dimmed with a note once it is full. */
class TinselTodayRowTest {

    @Test
    void countsUpToTheCap() {
        assertEquals("tinsel", TinselPay.todayRow(0).mark());
        assertEquals("Tinsel today  0 / 60", TinselPay.todayRow(0).text());
        assertEquals("Tinsel today  12 / 60", TinselPay.todayRow(12).text());
    }

    @Test
    void aFullDayIsDimmedAndSaysWhenMoreComes() {
        assertEquals("tinsel_full", TinselPay.todayRow(60).mark());
        assertEquals("Tinsel today  60 / 60  ·  more tomorrow", TinselPay.todayRow(60).text());
        assertEquals("Tinsel today  60 / 60  ·  more tomorrow", TinselPay.todayRow(75).text(), "never shows past the cap");
        assertEquals("Tinsel today  0 / 60", TinselPay.todayRow(-3).text());
    }
}
