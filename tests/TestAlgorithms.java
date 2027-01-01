package de.dearyear.app;
import java.util.*;
public class TestAlgorithms {
 static long day(int y,int m,int d){Calendar c=Calendar.getInstance();c.clear();c.set(y,m-1,d,12,0,0);return c.getTimeInMillis();}
 static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
 public static void main(String[] args){
  List<TripDetector.Point> p=new ArrayList<>();
  for(int d=1;d<=10;d++) p.add(new TripDetector.Point("home"+d,day(2026,1,d),49.3,7.1));
  p.add(new TripDetector.Point("trip1",day(2026,2,2),38.7,-9.1));p.add(new TripDetector.Point("trip2",day(2026,2,4),39.0,-9.0));
  p.add(new TripDetector.Point("return",day(2026,2,5),49.3,7.1));
  p.add(new TripDetector.Point("trip3",day(2026,2,7),48.8,2.4));p.add(new TripDetector.Point("trip4",day(2026,2,8),48.9,2.4));
  List<TripDetector.Region> r=TripDetector.regions(p);
  check(r.get(0).days>=10,"home ranks by unique days");
  List<TripDetector.Suggestion> t=TripDetector.suggest(p,r.get(0),80);
  check(t.size()==2,"two trips separated by home day");
  check(t.get(1).points==2&&t.get(1).end==TripDetector.nextDay(TripDetector.day(day(2026,2,4))),"trip dates inclusive");
  check(TripDetector.distance(49.3,7.1,49.3,7.1)<.01,"distance self");
  List<HighlightPicker.Candidate<String>> a=new ArrayList<>();
  for(int i=0;i<100;i++)a.add(new HighlightPicker.Candidate<>("busy"+i,day(2026,3,1),i));
  a.add(new HighlightPicker.Candidate<>("quiet2",day(2026,3,2),1));a.add(new HighlightPicker.Candidate<>("quiet3",day(2026,3,3),1));
  List<String> s=HighlightPicker.pick(a,3);
  check(s.equals(Arrays.asList("busy99","quiet2","quiet3")),"quality and day diversity");
  check(HighlightPicker.pick(a,0).isEmpty(),"empty limit");
  check(HighlightPicker.pick(a,200).size()==102,"limit beyond inputs");
  check(TripDetector.distance(0,179.5,0,-179.5)<120,"antimeridian distance");
  System.out.println("PASS: Reisezeitraum, Trennung, Heimregion nach Fototagen, Distanz, Highlights-Qualität und Tagesvielfalt");
 }
}
