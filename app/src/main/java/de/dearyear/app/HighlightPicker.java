package de.dearyear.app;
import java.util.*;

// A deliberately small, testable local ranking model. Scores suggest quality only;
// no status changes, no automatic rejections. Temporal diversity is prioritized.
final class HighlightPicker {
    static final class Candidate<T> {
        final T item; final long date;final double quality;
        Candidate(T item,long date,double quality){this.item=item;this.date=date;this.quality=quality;}
    }
    static <T> List<T> pick(List<Candidate<T>> items,int limit){
        if(limit<=0||items.isEmpty())return Collections.emptyList();
        TreeMap<Long,List<Candidate<T>>> byDay=new TreeMap<>();
        for(Candidate<T> c:items)byDay.computeIfAbsent(TripDetector.day(c.date),d->new ArrayList<>()).add(c);
        ArrayList<List<Candidate<T>>> days=new ArrayList<>(byDay.values());
        for(List<Candidate<T>> day:days)day.sort(Comparator.comparingDouble((Candidate<T> c)->c.quality).reversed().thenComparingLong(c->c.date));
        List<Candidate<T>> selected=new ArrayList<>();
        if(days.size()>limit){
            for(int i=0;i<limit;i++){int index=(int)Math.floor((i+.5)*days.size()/limit);selected.add(days.get(index).get(0));}
        }else{
            for(int round=0;selected.size()<limit;round++){
                boolean more=false;
                for(List<Candidate<T>> day:days)if(round<day.size()){selected.add(day.get(round));more=true;if(selected.size()==limit)break;}
                if(!more)break;
            }
        }
        selected.sort(Comparator.comparingLong(c->c.date));ArrayList<T> out=new ArrayList<>();for(Candidate<T> c:selected)out.add(c.item);return out;
    }
}
