package io.github.ningmeng123.mite.rules;

import io.github.ningmeng123.mite.rules.LunarWeatherRules.Weather;
import java.util.List;

/** End ticks are exclusive. Zero means absent, -1 means ongoing without a projected end. @author NingMeng123 */
public record WeatherForecast(long rainEnd, long thunderEnd, Outlook tomorrow) {
    public enum Outlook { CLEAR, RAIN, THUNDER }

    public static WeatherForecast project(long seed, long now, Weather active, boolean cycling,
            boolean frozenRain, boolean frozenThunder) {
        long tomorrowStart = now + 24000 - Math.floorMod(now + 6000, 24000);
        long tomorrowEnd = tomorrowStart + 24000;
        long rainEnd = 0, thunderEnd = 0;
        Outlook tomorrow = Outlook.CLEAR;
        long scheduledDay = Long.MIN_VALUE;
        List<Weather> events = List.of();

        // Visit weather boundaries, including events retained from the previous midnight by the server.
        for (long time = now; time < tomorrowEnd || cycling && time < tomorrowEnd + 2 * 24000
                && (rainEnd == -1 || thunderEnd == -1);) {
            long day = LunarWeatherRules.weatherDay(time);
            long tick = Math.floorMod(time, 24000);
            long dawn = time - tick;
            long next = dawn + (tick < 18000 ? 18000 : 24000);
            boolean rain, thunder;
            if (LunarCalendar.state(time, true).bloodPeriod()) {
                rain = LunarCalendar.daytime((int)tick);
                thunder = true;
                if (tick < 13000) next = Math.min(next, dawn + 13000);
                else if (tick < 23001) next = Math.min(next, dawn + 23001);
            } else if (cycling) {
                if (scheduledDay != day) {
                    scheduledDay = day;
                    events = LunarWeatherRules.schedule(seed, day);
                }
                active = LunarWeatherRules.activeAt(time, active, events);
                rain = active != null;
                thunder = rain && active.thunderingAt(time);
                if (rain) {
                    next = Math.min(next, active.end());
                    if (active.stormStart() > time) next = Math.min(next, active.stormStart());
                    if (thunder) next = Math.min(next, active.stormEnd());
                } else {
                    for (Weather event : events) if (event.start() > time) next = Math.min(next, event.start());
                }
            } else {
                rain = frozenRain;
                thunder = rain && frozenThunder;
            }
            if (time == now) {
                rainEnd = rain ? -1 : 0;
                thunderEnd = thunder ? -1 : 0;
            } else {
                if (rainEnd == -1 && !rain) rainEnd = time;
                if (thunderEnd == -1 && !thunder) thunderEnd = time;
            }
            if (time >= tomorrowStart && time < tomorrowEnd) {
                if (thunder) tomorrow = Outlook.THUNDER;
                else if (rain && tomorrow == Outlook.CLEAR) tomorrow = Outlook.RAIN;
            }
            time = next;
        }
        return new WeatherForecast(rainEnd, thunderEnd, tomorrow);
    }
}
