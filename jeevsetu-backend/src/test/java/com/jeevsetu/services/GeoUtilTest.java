package com.jeevsetu.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// The Haversine distance and the "nearby box" used for the SOS and clinic lists
class GeoUtilTest {

    // Badlapur East and Thane station (two of the demo places)
    private static final double BADLAPUR_LAT = 19.1551, BADLAPUR_LNG = 73.2650;
    private static final double THANE_LAT = 19.1860, THANE_LNG = 72.9750;

    @Test
    @DisplayName("the same place is 0 km away")
    void samePlaceIsZero() {
        assertThat(GeoUtil.distanceKm(BADLAPUR_LAT, BADLAPUR_LNG, BADLAPUR_LAT, BADLAPUR_LNG)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("1 degree of latitude is about 111.2 km")
    void oneDegreeOfLatitude() {
        // 2 * PI * 6371 / 360 = 111.19 km
        assertThat(GeoUtil.distanceKm(19.0, 73.0, 20.0, 73.0)).isCloseTo(111.19, within(0.01));
    }

    @Test
    @DisplayName("a degree of longitude is shorter away from the equator")
    void longitudeShrinksWithLatitude() {
        double atEquator = GeoUtil.distanceKm(0, 73.0, 0, 74.0);
        double atMumbai = GeoUtil.distanceKm(19.0, 73.0, 19.0, 74.0);
        assertThat(atMumbai).isLessThan(atEquator);
        assertThat(atMumbai).isCloseTo(atEquator * Math.cos(Math.toRadians(19.0)), within(0.1));
    }

    @Test
    @DisplayName("Badlapur to Thane is about 30 km, the same both ways")
    void badlapurToThane() {
        double there = GeoUtil.distanceKm(BADLAPUR_LAT, BADLAPUR_LNG, THANE_LAT, THANE_LNG);
        double back = GeoUtil.distanceKm(THANE_LAT, THANE_LNG, BADLAPUR_LAT, BADLAPUR_LNG);
        assertThat(there).isBetween(30.0, 31.0);
        assertThat(back).isCloseTo(there, within(1e-9));
    }

    @Test
    @DisplayName("the box is a little bigger than the circle, so no nearby place is missed")
    void boxContainsTheCircle() {
        double km = 10;
        double[] box = GeoUtil.box(BADLAPUR_LAT, BADLAPUR_LNG, km);   // { minLat, maxLat, minLng, maxLng }

        assertThat(box[0]).isLessThan(BADLAPUR_LAT);
        assertThat(box[1]).isGreaterThan(BADLAPUR_LAT);
        assertThat(box[2]).isLessThan(BADLAPUR_LNG);
        assertThat(box[3]).isGreaterThan(BADLAPUR_LNG);

        // the middle of each side is at least 10 km away (so the whole 10 km circle is inside)
        assertThat(GeoUtil.distanceKm(BADLAPUR_LAT, BADLAPUR_LNG, box[1], BADLAPUR_LNG)).isGreaterThanOrEqualTo(km - 0.1);
        assertThat(GeoUtil.distanceKm(BADLAPUR_LAT, BADLAPUR_LNG, BADLAPUR_LAT, box[3])).isGreaterThanOrEqualTo(km - 0.1);
    }

    @Test
    @DisplayName("the box never divides by 0 at the pole")
    void boxAtThePole() {
        double[] box = GeoUtil.box(90.0, 0.0, 10);
        for (double v : box) {
            assertThat(Double.isFinite(v)).isTrue();
        }
    }

    @Test
    @DisplayName("distances are rounded to 1 decimal")
    void roundsToOneDecimal() {
        assertThat(GeoUtil.round1(1.234)).isEqualTo(1.2);
        assertThat(GeoUtil.round1(1.25)).isEqualTo(1.3);
        assertThat(GeoUtil.round1(0.04)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("no distance when a place is unknown")
    void nullWhenPlaceUnknown() {
        assertThat(GeoUtil.distanceOrNull(null, BADLAPUR_LNG, THANE_LAT, THANE_LNG)).isNull();
        assertThat(GeoUtil.distanceOrNull(BADLAPUR_LAT, BADLAPUR_LNG, THANE_LAT, null)).isNull();
        assertThat(GeoUtil.distanceOrNull(BADLAPUR_LAT, BADLAPUR_LNG, THANE_LAT, THANE_LNG))
                .isEqualTo(GeoUtil.round1(GeoUtil.distanceKm(BADLAPUR_LAT, BADLAPUR_LNG, THANE_LAT, THANE_LNG)));
    }
}
