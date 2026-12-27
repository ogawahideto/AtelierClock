package art.hideto.stoneclock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import android.os.*;
import android.content.*;
import android.graphics.*;
import java.io.*;
import java.util.*;
import org.json.*;

public class Atelier extends WallpaperService {
 public Engine onCreateEngine(){return new Studio();}
 final class Studio extends Engine implements Runnable {
  final HandlerThread thread=new HandlerThread("CarveClock",android.os.Process.THREAD_PRIORITY_BACKGROUND);
  Handler h; PowerManager power;
  volatile boolean visible,ready,alive=true;
  final boolean wood=false;
  Bitmap[] tile=new Bitmap[4],cut=new Bitmap[10];Bitmap tool;
  float[][][] paths=new float[10][][];
  Paint pen=new Paint(3);
  final BroadcastReceiver changes=new BroadcastReceiver(){public void onReceive(Context c,Intent i){refresh();}};
  public void onCreate(SurfaceHolder surface){
   super.onCreate(surface);setTouchEventsEnabled(false);power=getSystemService(PowerManager.class);
   thread.start();h=new Handler(thread.getLooper());
   IntentFilter f=new IntentFilter();
   for(String a:new String[]{Intent.ACTION_SCREEN_OFF,Intent.ACTION_SCREEN_ON,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,PowerManager.ACTION_POWER_SAVE_MODE_CHANGED})f.addAction(a);
   registerReceiver(changes,f);
  }
  boolean running(){return alive&&visible&&ready&&power.isInteractive();}
  void refresh(){if(h!=null){h.removeCallbacks(this);if(running())h.post(this);}}
  public void onSurfaceChanged(SurfaceHolder s,int fmt,int x,int y){super.onSurfaceChanged(s,fmt,x,y);ready=x>0&&y>0;refresh();}
  public void onVisibilityChanged(boolean v){visible=v;refresh();}
  public void onSurfaceDestroyed(SurfaceHolder s){ready=false;refresh();super.onSurfaceDestroyed(s);}
  public void onDestroy(){alive=false;unregisterReceiver(changes);h.removeCallbacksAndMessages(null);thread.quitSafely();super.onDestroy();}
  Bitmap image(String name)throws IOException{
   try(InputStream in=getAssets().open(name)){return BitmapFactory.decodeStream(in);}
  }
  void load()throws Exception{
   for(int i=0;i<4;i++)tile[i]=image("tile"+i+".webp");
   for(int i=0;i<10;i++)cut[i]=image("cut"+i+".webp");
   try(Scanner in=new Scanner(getAssets().open("points.json"),"UTF-8")){
    JSONArray all=new JSONArray(in.useDelimiter("\\A").next());
    for(int i=0;i<10;i++){
     JSONArray digit=all.getJSONArray(i);paths[i]=new float[digit.length()][];
     for(int j=0;j<digit.length();j++){
      JSONArray line=digit.getJSONArray(j);
      float[] p=paths[i][j]=new float[line.length()*2];
      for(int k=0;k<p.length;k++)p[k]=(float)line.getJSONArray(k/2).getDouble(k%2);
     }
    }
   }
   tool=image("tool.png");
  }
  String fmt(String f,long t){return new java.text.SimpleDateFormat(f,Locale.UK).format(new Date(t)).toUpperCase(Locale.UK);}
  void text(Canvas c,String s,float y,float size,int color){
   pen.setTextSize(size);pen.setTextAlign(Paint.Align.CENTER);pen.setTypeface(Typeface.SERIF);pen.setColor(color);
   c.drawText(s,0,y,pen);
  }
  final RectF face=new RectF(-170,-170,170,170);
  void draw(Canvas c,long now,float sec){
   String time=fmt("HHmm",now),old=fmt("HHmm",now-60000);
   int w=c.getWidth(),h=c.getHeight();boolean tall=w<h;
   float scale=Math.min(w/(tall?780f:1620f),h/(tall?1370f:890f));
   c.save();c.translate(w/2f,h/2f);c.scale(scale,scale);
   int gold=wood?0xffcf9554:0xffc9aa75,ink=wood?0xffedc995:0xffd9dfe2;
   pen.setShader(new RadialGradient(-160,-220,Math.max(w,h)/scale*.82f,wood?0xff593322:0xff444c4e,wood?0xff100906:0xff080e14,Shader.TileMode.CLAMP));
   c.drawPaint(pen);pen.setShader(null);
   float Y=tall?380:184;
   text(c,fmt("EEEE",now),-Y-110,32,gold);text(c,fmt("d MMMM yyyy",now),-Y-40,54,ink);
   text(c,"Hideto Ogawa",Y+86,40,ink);text(c,"CREATED WITH CODEX",Y+125,19,gold);
   for(int j:new int[]{-1,1})c.drawCircle(tall?j*25:0,tall?0:j*42,11,pen);
   float sum=0;
   for(int i=0;i<4;i++)if(old.charAt(i)!=time.charAt(i))for(float[] p:paths[time.charAt(i)-48])sum+=p.length*.69f+20;
   float cursor=(sec-2)/58*sum,tx=0,ty=0,angle=0;boolean active=false;
   for(int pass=0;pass<2;pass++)for(int i=0;i<4;i++){
    float x=tall?(i%2==0?-177:177):new int[]{-560,-208,208,560}[i],y=tall?(i<2?-185:185):0;
    boolean change=time.charAt(i)!=old.charAt(i);
    int d=(change&&sec<.92f?old:time).charAt(i)-48;
    c.save();c.translate(x,y);
    if(change&&sec<1.84)c.scale(1,Math.abs((float)Math.cos(Math.PI*sec/1.84)));
    pen.setAlpha(255);
    if(pass==0){
     c.drawBitmap(tile[(i+d)%4],null,face,pen);
     if(!change||sec<.92f||sec>=60)c.drawBitmap(cut[d],null,face,pen);
    }
    if(change&&sec>=2&&sec<60)for(float[] p:paths[d]){
     float len=p.length*(pass==0?.19f:.5f);
     if(cursor>=0){
      int k=2*(int)((p.length/2-1)*Math.min(1,cursor/len));
      Path mask=new Path();mask.moveTo(p[0],p[1]);
      for(int j=2;j<=k;j+=2)mask.lineTo(p[j],p[j+1]);
      Paint stroke=new Paint(1);stroke.setStyle(Paint.Style.STROKE);stroke.setStrokeWidth(44);stroke.setStrokeCap(Paint.Cap.ROUND);stroke.setStrokeJoin(Paint.Join.ROUND);
      Path region=new Path();stroke.getFillPath(mask,region);
      c.save();c.clipPath(region);pen.setAlpha(pass==0?125:255);c.drawBitmap(cut[d],null,face,pen);c.restore();
      if(cursor<len){
       int a=Math.max(0,k-4),b=Math.min(p.length-2,k+4);
       active=true;tx=x+p[k];ty=y+p[k+1];angle=(float)Math.toDegrees(Math.atan2(p[b+1]-p[a+1],p[b]-p[a]))-78;
      }
     }
     cursor-=len+10;
    }
    c.restore();
   }
   if(active){
    pen.setAlpha(255);c.save();c.translate(tx,ty);c.rotate(angle);
    if(!wood)c.translate(0,-11*Math.abs((float)Math.sin(sec*2)));
    c.drawBitmap(tool,null,new RectF(-36,-315,36,5),pen);c.restore();
    for(int j=0;j<13;j++){
     float f=(sec*.62f+j*.119f)%1,X=tx+62*f*(float)Math.sin(j*82),Z=ty-107*f+185*f*f;
     pen.setColor(wood?0xfff5bf79:0xffc1cccc);pen.setAlpha((int)(255*(1-f*f)));
     if(wood){pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(3);c.drawArc(X-6,Z-6,X+6,Z+6,f*360,250,false,pen);pen.setStyle(Paint.Style.FILL);}
     else c.drawRect(X-4,Z-3,X+4,Z+3,pen);
    }
   }
   pen.setAlpha(255);c.restore();
  }
  public void run(){
   if(!running())return;
   try{if(tool==null)load();}catch(Exception e){android.util.Log.e("Carve","assets",e);return;}
   long now=System.currentTimeMillis();
   float sec=power.isPowerSaveMode()?60:Math.min(60,now%60000/166.667f);
   SurfaceHolder sh=getSurfaceHolder();Canvas c=null;
   try{if(running()){c=sh.lockCanvas();if(c!=null)draw(c,now,sec);}}
   finally{if(c!=null)sh.unlockCanvasAndPost(c);}
   long delay=Math.max(1,60000-now%60000-(System.currentTimeMillis()-now));
   if(running()){h.removeCallbacks(this);h.postDelayed(this,sec<60||c==null?Math.min(delay,66):delay);}
  }
 }
}
