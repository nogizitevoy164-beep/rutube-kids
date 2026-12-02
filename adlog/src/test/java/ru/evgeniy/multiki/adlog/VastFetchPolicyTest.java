package ru.evgeniy.multiki.adlog;

import org.junit.Test;

import static org.junit.Assert.*;

public class VastFetchPolicyTest {

    @Test
    public void allowsKnownVastHosts() {
        assertTrue(VastFetchPolicy.allows("https://a.rutube.ru/api/v1/ad?pub_id=Rutube&ac_request_id=1"));
        assertTrue(VastFetchPolicy.allows("https://playoptions.rutube.ru/adfoxsdk?ownerId=277740&p1=dfdgi"));
    }

    @Test
    public void deniesUnresolvedMacros() {
        String r = VastFetchPolicy.reasonDenied(
                "https://a.rutube.ru/api/v1/ad?ac_request_id={{ac_request_id}}");
        assertNotNull(r);
        assertTrue(r.contains("макрос"));
    }

    @Test
    public void deniesPixelsAndHls() {
        assertNotNull(VastFetchPolicy.reasonDenied("https://example.com/impression?id=1"));
        assertNotNull(VastFetchPolicy.reasonDenied("https://goya.rutube.ru/stat"));
        assertNotNull(VastFetchPolicy.reasonDenied("https://cdn.rutube.ru/video/master.m3u8"));
    }
}
