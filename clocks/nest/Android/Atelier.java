package art.hideto.nestclock;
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
  final HandlerThread thread=new HandlerThread("NestClock",android.os.Process.THREAD_PRIORITY_BACKGROUND);
  Handler h; PowerManager power;
  volatile boolean visible,ready,alive=true;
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
  Bitmap[] birds=new Bitmap[144],twigs=new Bitmap[12];Bitmap sky,perch;
  float[][][] pieces=new float[10][][];
  boolean portrait;
  void load()throws Exception{
   for(int i=0;i<144;i++)birds[i]=image("b"+i+".png");
   for(int i=0;i<12;i++)twigs[i]=image("t"+i+".png");
   try(Scanner in=new Scanner(getAssets().open("layout.json"),"UTF-8")){
    JSONArray all=new JSONArray(in.useDelimiter("\\A").next());
    for(int i=0;i<10;i++){
     JSONArray digit=all.getJSONArray(i);
     pieces[i]=new float[digit.length()][4];
     for(int j=0;j<digit.length();j++)for(int k=0;k<4;k++)pieces[i][j][k]=(float)digit.getJSONArray(j).getDouble(k);
    }
   }
   perch=image("perch.png");
  }
  String fmt(String f,long t){return new java.text.SimpleDateFormat(f,Locale.UK).format(new Date(t));}
  void label(Canvas c,String text,float y,float size,int style){
   pen.setTypeface(Typeface.create(Typeface.SERIF,style));pen.setTextAlign(Paint.Align.CENTER);
   pen.setTextSize(size);c.drawText(text,0,y,pen);
  }
  void stick(Canvas c,int id,float x,float y,float angle,float len,float opacity){
   c.save();c.translate(x,y);c.rotate((float)Math.toDegrees(angle));
   pen.setAlpha((int)(255*opacity));float width=68*len/105;
   c.drawBitmap(twigs[id%12],null,new RectF(-width,-49,width,49),pen);pen.setAlpha(255);c.restore();
  }
  final float[] sizes={1,1.04f,1.05f,.95f,.85f,1.02f},rates={4.2f,4.5f,4,4.9f,5.3f,4.35f};
  void fly(Canvas c,int id,float x,float y,float angle,float len,float u,int dir,float sec,float W,float H,int kind){
   boolean arriving=u<.52f;
   float v=arriving?1-u/.52f:(u-.52f)/.48f,e=v*v*(2-v);
   float side=arriving?-dir:dir;
   float X=x+(side*(W/2+270)-x)*e;
   float Y=(float)(y-(y+H*(arriving?.29:.43))*e-124*Math.sin(v*Math.PI)+9*Math.sin(u*Math.PI*6+id)*Math.sin(v*Math.PI));
   double tilt=(arriving?.28:-.28)*Math.sin(v*Math.PI)+(arriving?.08:-.08)*v;
   if(arriving){
    float a=angle;
    while(a>Math.PI/2)a-=Math.PI;
    while(a< -Math.PI/2)a+=Math.PI;
    stick(c,id,X,Y,angle+(dir*.21f-a)*Math.min(1,3*v*v),len,1);
   }
   c.save();c.translate(X,Y);c.scale(dir*sizes[kind],sizes[kind]);c.rotate((float)Math.toDegrees(tilt));
   int frame=(int)((sec*rates[kind]*.27+id*.37)*24)%24;
   c.drawBitmap(birds[kind*24+frame],null,new RectF(-222,-110,18,110),pen);c.restore();
  }
  long minute=-1;String now,prev,date,day;
  void draw(Canvas c,long ms,float sec){
   if(minute!=ms/60000){
    minute=ms/60000;now=fmt("HHmm",ms);prev=fmt("HHmm",ms-60000);
    date=fmt("d MMMM yyyy",ms);day=fmt("EEEE",ms).toUpperCase(Locale.UK);
   }
   int w=c.getWidth(),h=c.getHeight();boolean tall=h>w;
   if(sky==null||tall!=portrait){
    try{sky=image(tall+".jpg");portrait=tall;}catch(IOException e){return;}
   }
   float k=Math.min(w/(tall?820f:1680f),h/(tall?1480f:950f)),W=w/k,H=h/k;
   pen.setColor(Color.WHITE);c.drawBitmap(sky,null,new Rect(0,0,w,h),pen);
   c.save();c.translate(w*.5f,h*.5f);c.scale(k,k);
   int base=tall?393:175;
   pen.setColor(0xff22473f);pen.setLetterSpacing(.22f);
   label(c,day,-base-129,28,Typeface.BOLD);pen.setLetterSpacing(0);
   label(c,date,-base-61,52,Typeface.NORMAL);
   for(int j:new int[]{-1,1}){
    float X=tall?0:j*376,Y=tall?(j<0?-70:363):146;
    c.drawBitmap(perch,null,new RectF(X-370,Y-88,X+370,Y+62),pen);
    float x=tall?j*26:0,y=tall?0:j*56;
    pen.setColor(0xffb43b14);c.drawCircle(x,y,17,pen);pen.setColor(0xffffd99c);c.drawCircle(x-5,y-6,4,pen);
   }
   pen.setShadowLayer(6,0,2,0xff142922);pen.setColor(0xfffff9dc);
   label(c,"Hideto Ogawa",H*.399f,36,Typeface.ITALIC);
   label(c,"C R E A T E D   W I T H   C O D E X",H*.399f+31,17,Typeface.NORMAL);pen.clearShadowLayer();
   for(int pass=0;pass<2;pass++)for(int i=0;i<4;i++){
    float X=tall?(i%2==0?-182:182):new int[]{-539,-213,213,539}[i],Y=tall?(i<2?-222:211):-6;
    boolean change=now.charAt(i)!=prev.charAt(i);
    if(change&&pass==0&&sec<2.2f){
     int j=0;
     for(float[] a:pieces[prev.charAt(i)-48]){
      float f=Math.max(0,sec-.035f*j);
      stick(c,j+i*3,X+a[0]+(float)Math.sin(j*8)*f*68,Y+a[1]+535*f*f,a[2]+f*(float)Math.cos(j)*3,a[3],Math.max(0,1-f*.71f));j++;
     }
    }
    float[][] list=pieces[now.charAt(i)-48];float dur=55f/list.length;
    for(int j=0;j<list.length;j++){
     float[] a=list[j];float u=(sec-1.5f-i*.38f-j*dur)/(dur+1.7f);
     if(pass==0&&(!change||u>=.52f))stick(c,j+i*3,X+a[0],Y+a[1],a[2],a[3],1);
     if(pass==1&&change&&u>=0&&u<1)fly(c,j+i*3,X+a[0],Y+a[1],a[2],a[3],u,i%2==0?-1:1,sec,W,H,(j+i+Integer.parseInt(now.substring(2)))%6);
    }
   }
   c.restore();
  }
  public void run(){
   if(!running())return;
   try{if(perch==null)load();}catch(Exception e){android.util.Log.e("Nest","assets",e);return;}
   long now=System.currentTimeMillis();
   float sec=power.isPowerSaveMode()?60:Math.min(60,now%60000/250f);
   SurfaceHolder sh=getSurfaceHolder();Canvas c=null;
   try{if(running()){c=sh.lockCanvas();if(c!=null)draw(c,now,sec);}}
   finally{if(c!=null)sh.unlockCanvasAndPost(c);}
   long delay=Math.max(1,60000-now%60000-(System.currentTimeMillis()-now));
   if(running()){h.removeCallbacks(this);h.postDelayed(this,sec<60||c==null?Math.min(delay,48):delay);}
  }
 }
}
