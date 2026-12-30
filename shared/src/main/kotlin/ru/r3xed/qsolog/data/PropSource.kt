package ru.r3xed.qsolog.data

/** Where the conditions come from: the label on a card of «Прохождение» and the page it opens, made for people. */
enum class PropSource(val label: String, val url: String) {
    HAMQSL("hamqsl.com · N0NBH", "https://www.hamqsl.com/solar.html"),
    KP("NOAA SWPC · Kp", "https://www.swpc.noaa.gov/products/planetary-k-index"),
    FLUX("NOAA SWPC · F10.7", "https://www.swpc.noaa.gov/phenomena/f107-cm-radio-emissions"),
    FLARES("NOAA SWPC · X-ray", "https://www.swpc.noaa.gov/products/goes-x-ray-flux"),
    DRAP("NOAA SWPC · D-RAP", "https://www.swpc.noaa.gov/products/d-region-absorption-predictions-d-rap"),
    AURORA("NOAA SWPC · Aurora", "https://www.swpc.noaa.gov/products/aurora-30-minute-forecast"),
    KC2G("prop.kc2g.com", "https://prop.kc2g.com/"),
    PSK("PSK Reporter", "https://pskreporter.info/pskmap.html"),
    CELESTRAK("CelesTrak", "https://celestrak.org/"),
    SATNOGS("SatNOGS DB · CC BY-SA 4.0", "https://db.satnogs.org/"),
    WSPR("WSPRnet · wspr.live", "https://wspr.live/"),
    NCDXF("NCDXF/IARU", "https://www.ncdxf.org/beacon/"),
}
