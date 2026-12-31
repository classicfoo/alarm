package com.classicfoo.alarm;
import java.time.*;
final class AlarmMath {
    // A count of zero means daily indefinitely. Otherwise first date is day one.
    static long next(String first,String zone,int count,long now){
        LocalDateTime start=LocalDateTime.parse(first);ZoneId z=ZoneId.of(zone);
        LocalDate today=Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        long day=Math.max(0,java.time.temporal.ChronoUnit.DAYS.between(start.toLocalDate(),today));
        for(int i=0;i<2;i++,day++){if(count>0&&day>=count)return 0;long at=start.plusDays(day).atZone(z).toInstant().toEpochMilli();if(at>now)return at;}
        return 0;
    }
    static float gain(long ms){return Math.min(1f,.12f+.88f*ms/15000f);}
}
