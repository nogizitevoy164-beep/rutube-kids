package ru.evgeniy.multiki.adlog;

import org.junit.Test;

import static org.junit.Assert.*;

public class PlayerAdEventTest {

    @Test
    public void adStartPayloadFromRaichu() {
        PlayerAdEvent ev = PlayerAdEvent.parse("player:adStart",
                "{\"aformat\":\"preroll\",\"did\":\"x\",\"videoId\":\"abc\",\"e\":\"a_start\","
                        + "\"axurl\":\"https://a.rutube.ru/api/v1/ad?pub_id=Rutube&ac_request_id=1\"}");
        assertTrue(ev.isAdRelated());
        assertTrue(ev.adPlaybackStart);
        assertFalse(ev.adPlaybackEnd);
        assertEquals(AdPosition.PREROLL, ev.position);
        assertEquals("preroll", ev.aformat);
        assertEquals("https://a.rutube.ru/api/v1/ad?pub_id=Rutube&ac_request_id=1", ev.axurl);
        assertEquals("abc", ev.videoId);
    }

    @Test
    public void rollStatePlayAndComplete() {
        PlayerAdEvent play = PlayerAdEvent.parse("player:rollState",
                "{\"state\":\"play\",\"type\":\"preroll\"}");
        assertTrue(play.adPlaybackStart);
        assertEquals(AdPosition.PREROLL, play.position);
        PlayerAdEvent end = PlayerAdEvent.parse("player:rollState",
                "{\"state\":\"complete\",\"type\":\"preroll\"}");
        assertTrue(end.adPlaybackEnd);
    }

    @Test
    public void eventsDoNotCarryAdvertiserOrErid() {
        PlayerAdEvent ev = PlayerAdEvent.parse("player:adEnd",
                "{\"aformat\":\"preroll\",\"did\":\"x\",\"videoId\":\"abc\",\"e\":\"a_end\",\"axurl\":\"https://a.rutube.ru/api/v1/ad\"}");
        assertFalse(ev.rawData.contains("erid"));
        assertFalse(ev.rawData.contains("Advertiser"));
        assertTrue(ev.adPlaybackEnd);
    }

    @Test
    public void currentTimeIsIgnored() {
        PlayerAdEvent ev = PlayerAdEvent.parse("player:currentTime", "{\"time\":1}");
        assertFalse(ev.isAdRelated());
    }
}
