package app.obtura.exposure

/**
 * Light levels without a meter, as EV at ISO 100. Values from the exposure value table of
 * ANSI PH2.7-1986 (see docs/SOURCES.md). Bright sun = EV 15 is the "sunny 16" rule: f/16 at 1/ISO.
 */
enum class Light(val ev100: Int) {
    SNOW_SAND(16),
    SUN(15),
    HAZY_SUN(14),
    CLOUDY_BRIGHT(13),
    OVERCAST(12),
    SHADE(12),
    SUNSET(10),
    BRIGHT_STREET(8),
    INDOOR_BRIGHT(7),
    INDOOR_HOME(6),
    NIGHT_STREET(5),
}
