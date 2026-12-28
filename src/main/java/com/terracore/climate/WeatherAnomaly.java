package com.terracore.climate;

/**
 * Desvio do clima normal causado por um evento extremo. Quem provoca o evento só publica este registro em
 * {@link ExtremeWeather}; temperatura, sede, solo e vento o consultam sem conhecer a origem.
 *
 * @param celsius   graus somados ao ar da superfície
 * @param dryness   secura do ar, em que 1 é a de uma onda de calor comum
 * @param snowstorm se a chuva cai como neve mesmo fora do inverno
 */
public record WeatherAnomaly(double celsius, double dryness, boolean snowstorm, Wind wind) {
    public static final WeatherAnomaly NONE = new WeatherAnomaly(0, 0, false, Wind.CALM);
}
