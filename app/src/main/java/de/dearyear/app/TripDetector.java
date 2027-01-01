package de.dearyear.app;

import java.util.*;

final class TripDetector {
    static final long DAY = 86400000L;
    static final class Point {
        final String key; final long date; final double lat, lon;
        Point(String key,long date,double lat,double lon){this.key=key;this.date=date;this.lat=lat;this.lon=lon;}
    }
    static final class Region {
        final double lat, lon; final int days;
        Region(double lat,double lon,int days){this.lat=lat;this.lon=lon;this.days=days;}
    }
    static final class Suggestion {
        final long start,end; final int days,points; final double farthest;
        Suggestion(long start,long end,int days,int points,double farthest){this.start=start;this.end=end;this.days=days;this.points=points;this.farthest=farthest;}
    }
    static double distance(double lat1,double lon1,double lat2,double lon2) {
        double dy=Math.toRadians(lat2-lat1), dx=Math.toRadians(lon2-lon1);
        double h=Math.sin(dy/2)*Math.sin(dy/2)+Math.cos(Math.toRadians(lat1))*Math.cos(Math.toRadians(lat2))*Math.sin(dx/2)*Math.sin(dx/2);
        return 6371*2*Math.asin(Math.sqrt(Math.max(0,Math.min(1,h))));
    }
    static long day(long time){Calendar c=Calendar.getInstance();c.setTimeInMillis(time);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);return c.getTimeInMillis();}
    static long nextDay(long day){Calendar c=Calendar.getInstance();c.setTimeInMillis(day);c.add(Calendar.DATE,1);return c.getTimeInMillis();}
    static int dayGap(long a,long b){return (int)Math.round((day(b)-day(a))/(double)DAY);}
    // Rank frequent regions by distinct photo days, not number of burst photos.
    // Approximate 30 km bins; candidates are suggestions, never automatically chosen as home.
    static List<Region> regions(List<Point> points){
        class Bucket {
            double lat,lon;Set<Long> days=new HashSet<>();
            Bucket(Point p){lat=p.lat;lon=p.lon;}
        }
        Map<String,Bucket> bins=new HashMap<>();
        for(Point p:points){
            String key=Math.round(p.lat*3)+"/"+Math.round(p.lon*3);Bucket b=bins.computeIfAbsent(key,k->new Bucket(p));b.days.add(day(p.date));
        }
        ArrayList<Bucket> sorted=new ArrayList<>(bins.values());sorted.sort((a,b)->Integer.compare(b.days.size(),a.days.size()));
        List<Region> out=new ArrayList<>();
        for(Bucket b:sorted){
            boolean nearby=false;for(Region r:out)if(distance(b.lat,b.lon,r.lat,r.lon)<45){nearby=true;break;}
            if(!nearby)out.add(new Region(b.lat,b.lon,b.days.size()));
            if(out.size()==8)break;
        }
        return out;
    }
    static List<Suggestion> suggest(List<Point> points,Region home,double radius){
        TreeMap<Long,List<Point>> byDay=new TreeMap<>();
        for(Point p:points)byDay.computeIfAbsent(day(p.date),x->new ArrayList<>()).add(p);
        ArrayList<Suggestion> out=new ArrayList<>();long start=0,last=0;int days=0,n=0;double farthest=0;
        for(Map.Entry<Long,List<Point>> e:byDay.entrySet()){
            int near=0,far=0;double df=0;
            for(Point p:e.getValue()){double d=distance(home.lat,home.lon,p.lat,p.lon);if(d>=radius){far++;df=Math.max(df,d);}else if(d<radius*.6)near++;}
            boolean away=far>0;
            // Photos of home between trips are a strong boundary; tolerate up to two missing days.
            if(days>0&&((!away&&near>0)||dayGap(last,e.getKey())>3)){
                if(days>=2 || n>=5)out.add(new Suggestion(start,nextDay(last),days,n,farthest));
                days=0;n=0;farthest=0;
            }
            if(away){if(days==0)start=e.getKey();last=e.getKey();days++;n+=far;farthest=Math.max(farthest,df);}
        }
        if(days>=2 || n>=5)out.add(new Suggestion(start,nextDay(last),days,n,farthest));
        out.sort((a,b)->Long.compare(b.start,a.start));return out;
    }
}
