package com.mark.screenlingo;
import java.time.*;

/** Offline numerical determination of apparent solar longitude 15° (Qingming).
 * Low-order solar ephemeris; adequate for civil dates except near midnight boundaries. */
final class SolarTerms {
    static LocalDate qingming(int year,ZoneId zone){
        long lo=LocalDate.of(year,4,2).atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        long hi=lo+6*86400L;
        while(hi-lo>1){long m=(lo+hi)/2;if(longitude(m)<15)lo=m;else hi=m;}
        return Instant.ofEpochSecond(hi).atZone(zone).toLocalDate();
    }
    private static double longitude(long epoch){
        double t=(epoch/86400.0+2440587.5-2451545.0)/36525.0;
        double l=280.46646+36000.76983*t+0.0003032*t*t;
        double m=Math.toRadians(357.52911+35999.05029*t-0.0001537*t*t);
        double c=(1.914602-0.004817*t-0.000014*t*t)*Math.sin(m)+(0.019993-0.000101*t)*Math.sin(2*m)+0.000289*Math.sin(3*m);
        double lon=l+c-0.00569-0.00478*Math.sin(Math.toRadians(125.04-1934.136*t));
        return (lon%360+360)%360;
    }
}
