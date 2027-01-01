package de.dearyear.app;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;

final class RouteSketch extends View {
    private final List<TripDetector.Point> points;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    RouteSketch(Context c,List<TripDetector.Point> input){
        super(c);points=new ArrayList<>(input);points.sort(Comparator.comparingLong(x->x.date));
        setContentDescription("Schematische Verbindung der Aufnahmeorte, keine Straßenkarte.");
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);c.drawColor(0xff292b28);if(points.size()<2)return;
        float pad=24*getResources().getDisplayMetrics().density;
        double lon0=points.get(0).lon,lat0=points.get(0).lat;
        List<double[]> xy=new ArrayList<>();double minX=0,maxX=0,minY=0,maxY=0;
        for(TripDetector.Point q:points){
            double lon=q.lon-lon0;while(lon>180)lon-=360;while(lon< -180)lon+=360;
            double x=lon*Math.max(.1,Math.cos(Math.toRadians(lat0))),y=q.lat-lat0;
            xy.add(new double[]{x,y});minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);
        }
        double w=Math.max(.001,maxX-minX),h=Math.max(.001,maxY-minY),scale=Math.min((getWidth()-2*pad)/w,(getHeight()-2*pad)/h);
        if(scale<=0)return;float cx=getWidth()/2f,cy=getHeight()/2f;double mx=(minX+maxX)/2,my=(minY+maxY)/2;
        Path path=new Path();for(int i=0;i<xy.size();i++){double[] q=xy.get(i);float x=cx+(float)((q[0]-mx)*scale),y=cy-(float)((q[1]-my)*scale);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
        p.setColor(0xffdbc08b);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2*getResources().getDisplayMetrics().density);p.setStrokeCap(Paint.Cap.ROUND);c.drawPath(path,p);
        p.setStyle(Paint.Style.FILL);for(int i=0;i<xy.size();i++){double[] q=xy.get(i);float x=cx+(float)((q[0]-mx)*scale),y=cy-(float)((q[1]-my)*scale);c.drawCircle(x,y,(i==0||i==xy.size()-1)?6:2.7f,p);}
    }
}
