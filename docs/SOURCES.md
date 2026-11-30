# Sources

Each fact in Obtura comes from one of these sources. Facts that are not confirmed are marked in the app.

## Camera and lens

| Fact | Source |
|---|---|
| IIIf red dial: fast speeds 1000, 500, 200, 100, 75, 50, 25-1, B. Slow dial 1/25, 1/15, 1/10, 1/5, 1/2, 1, T. The slow dial rests on 25 for fast speeds; the top dial goes on 25-1 for slow speeds. Wind before you set the speed. Halfway settings only on the slow dial. | Leitz, *Leica IIIf* instructions (English), pages 6–8 and 25. Scan: <https://www.cameramanuals.org/leica_pdf/leica_if_iif_iiif.pdf> |
| Elmar 50 mm f/3.5: collapsible, "draw out, lock", aperture lever on the front, focusing lever with infinity catch | Same instructions, pages 9–12 |
| Depth of field example: 50 mm at f/11, focused at 25 ft, sharp from 12 ft to infinity | Same instructions, page 15. A unit test checks the app against it. |
| Twin eyepiece: rangefinder left, viewfinder right; coupled rangefinder | Same instructions, pages 16–18 |
| Camera drill, loading (leader 10 cm, two perforations), unloading (A/R lever) | Same instructions, pages 24–33 |
| Black dial (1950–52) and red dial (from about 1952) versions; non-geometric speeds on the black dial | [Wikipedia: Leica III](https://en.wikipedia.org/wiki/Leica_III), [camera-wiki: Leica IIIf](https://camera-wiki.org/wiki/Leica_IIIf) |
| Electronic flash: black dial 1/30 with synchro 2; red dial 1/50 with synchro 20; synchro numbers are a delay in milliseconds | camera-wiki: Leica IIIf, citing Morgan and Lester, *Leica Manual and Data Book* (1955), p. 167 |
| Elmar aperture scale: old 3.5–18 scale before about 1946, then 3.5–16, later to 22 | [lens-db: Leitz Elmar 50mm F/3.5](https://lens-db.com/leitz-elmar-50mm-f35-i-1930/) |

**Not confirmed by a manual:** the slow-dial figures of the black-dial IIIf (1/15, 1/8, 1/4, 1/2, 1). The app asks the user to compare them with the camera. The dioptre lever under the rewind knob is described as "on most III models".

## Exposure

| Fact | Source |
|---|---|
| EV = log₂(N²/t); EV at ISO 100 = EV − log₂(ISO/100) | Standard definition; [Wikipedia: Exposure value](https://en.wikipedia.org/wiki/Exposure_value) |
| Light levels without a meter (snow 16, sun 15, hazy 14, cloudy bright 13, heavy overcast 12, open shade 12, after sunset 10, bright street 8, office 7, home 5–7, dark street 5) | ANSI PH2.7-1986 table, as given in Wikipedia: Exposure value |
| Sunny 16 rule: f/16 at 1/ISO in bright sun | [Wikipedia: Sunny 16 rule](https://en.wikipedia.org/wiki/Sunny_16_rule) |
| Phone meter: exposure time, sensitivity, post-RAW boost and aperture from the camera's automatic exposure | Android `CaptureResult` (`SENSOR_EXPOSURE_TIME`, `SENSOR_SENSITIVITY`, `CONTROL_POST_RAW_SENSITIVITY_BOOST`, `LENS_APERTURE`) |
| Hand-held rule: not slower than 1/focal length | Common rule of thumb for 35 mm film |
| Negative film tolerates overexposure better than underexposure; slide film has about ±½ stop | Film manufacturers' data sheets (for example Kodak and Ilford) |
| Reciprocity failure at 1 s and longer | Film manufacturers' data sheets |

## Optics

| Fact | Source |
|---|---|
| Hyperfocal distance H = f²/(N·c) + f; near and far limits | [Wikipedia: Depth of field](https://en.wikipedia.org/wiki/Depth_of_field), [Hyperfocal distance](https://en.wikipedia.org/wiki/Hyperfocal_distance) |
| Circle of confusion 0.03 mm for 35 mm film | Leitz used 1/30 mm; the IIIf manual example agrees (see above) |
| Angle of view of 50 mm on 24 × 36 mm: about 47° diagonal | 2·atan(43.3 / (2·50)) |
| f-number N = f / D; light ∝ 1/N² | Standard optics |
