package de.dearyear.app;
final class Trip {
    final String id, name, album; final long start,end;
    Trip(String id,String name,long start,long end,String album){this.id=id;this.name=name;this.start=start;this.end=end;this.album=album;}
    boolean includes(long time){return time>=start&&time<end;}
}
