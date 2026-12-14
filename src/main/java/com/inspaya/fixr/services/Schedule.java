package com.inspaya.fixr.services;

import java.time.ZoneId;
import java.time.ZonedDateTime;

public class Schedule {
    public final static ZoneId zone = ZoneId.of("Africa/Lagos");

    public static ZonedDateTime forNow(){
        return ZonedDateTime.now(zone);
    }

    public static ZonedDateTime forHours(long hoursFromNow){
        if(hoursFromNow < 0)
            throw new IllegalArgumentException("Cannot schedule in negative time");
        if(hoursFromNow == 0)
            return forNow();
        return forNow().plusHours(hoursFromNow);
    }

    public static ZonedDateTime forMinutes(long minutesFromNow){
        if(minutesFromNow < 0)
            throw new IllegalArgumentException("Cannot schedule in negative time");
        if(minutesFromNow == 0)
            return forNow();
        return forNow().plusMinutes(minutesFromNow);
    }
}
