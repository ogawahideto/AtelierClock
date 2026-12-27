package art.hideto.sandclock;

import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import android.os.*;
import android.content.*;
import android.graphics.*;
import java.io.*;
import java.util.*;
import java.text.SimpleDateFormat;

public class Atelier extends WallpaperService {
 public Engine onCreateEngine(){return new Studio();}
 static final class Stroke {
  int color,n;
  float[] xy;
  Stroke(DataInputStream in)throws IOException{
   color=0xff000000|in.readInt();n=in.readInt();
   xy=new float[4*n];
   for(int i=0;i<xy.length;i++)xy[i]=in.readFloat();
  }
 }
 static final class Mark {
  Stroke s;float x,y;int start,end,done;
  Mark(Stroke a,float b,float c,int d){s=a;x=b;y=c;start=d+25;end=start+36+a.n;}
 }
 final class Studio extends Engine implements Runnable {
  final HandlerThread thread=new HandlerThread("SandClock",android.os.Process.THREAD_PRIORITY_BACKGROUND);
  Handler h;
  PowerManager power;
  volatile boolean visible,ready,alive=true;
  volatile int width,height;
  Stroke[][] data;
  Bitmap sheet,sign,old;
  int[] wipes=new int[4];int wipeCount;
  Canvas page;
  Paint pen=new Paint(3);
  float zoom;
  int w,H,total,lastW,lastH;
  long minute=-1,started;
  String previous="";
  ArrayList<Mark> work=new ArrayList<>();
  final BroadcastReceiver changes=new BroadcastReceiver(){
   public void onReceive(Context c,Intent i){refresh();}
  };
  public void onCreate(SurfaceHolder surface){
   super.onCreate(surface);
   setTouchEventsEnabled(false);
   power=getSystemService(PowerManager.class);
   thread.start();h=new Handler(thread.getLooper());
   IntentFilter f=new IntentFilter();
   for(String a:new String[]{Intent.ACTION_SCREEN_OFF,Intent.ACTION_SCREEN_ON,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,PowerManager.ACTION_POWER_SAVE_MODE_CHANGED})f.addAction(a);
   registerReceiver(changes,f);
  }
  boolean running(){return alive&&visible&&ready&&power.isInteractive();}
  void refresh(){
   if(h==null||!alive)return;
   h.removeCallbacksAndMessages(null);
   h.post(new Runnable(){public void run(){
    h.removeCallbacks(Studio.this);minute=-1;previous="";old=null;
    if(running())Studio.this.run();
    else{sheet=null;page=null;work.clear();}
   }});
  }
  public void onSurfaceChanged(SurfaceHolder s,int fmt,int x,int y){
   super.onSurfaceChanged(s,fmt,x,y);width=x;height=y;ready=x>0&&y>0;refresh();
  }
  public void onVisibilityChanged(boolean v){visible=v;refresh();}
  public void onSurfaceDestroyed(SurfaceHolder s){ready=false;refresh();super.onSurfaceDestroyed(s);}
  public void onDestroy(){
   alive=false;unregisterReceiver(changes);h.removeCallbacksAndMessages(null);thread.quitSafely();super.onDestroy();
  }
  void load()throws IOException{
   try(DataInputStream in=new DataInputStream(new BufferedInputStream(getAssets().open("paint.bin")))){
    data=new Stroke[40][];
    for(int i=0;i<40;i++){
     data[i]=new Stroke[in.readInt()];
     for(int j=0;j<data[i].length;j++)data[i][j]=new Stroke(in);
    }
   }
   try(InputStream in=getAssets().open("sign.png")){sign=BitmapFactory.decodeStream(in);}
  }
  void paper(Date date){
   lastW=width;lastH=height;
   float quality=Math.min(1,2160f/Math.max(lastW,lastH));
   w=Math.max(1,Math.round(lastW*quality));H=Math.max(1,Math.round(lastH*quality));
   if(sheet==null||sheet.getWidth()!=w||sheet.getHeight()!=H){
    sheet=Bitmap.createBitmap(w,H,Bitmap.Config.ARGB_8888);page=new Canvas(sheet);
   }
   boolean tall=H>w;
   zoom=Math.min(w/(tall?990f:2050f),H/(tall?1620f:940f));
   pen.reset();pen.setFlags(3);
   pen.setShader(new RadialGradient(w*.47f,H*.39f,Math.max(w,H)*.78f,0xff203844,0xff09111e,Shader.TileMode.CLAMP));
   page.drawRect(0,0,w,H,pen);pen.setShader(null);
   pen.setColor(0x08efd091);
   for(int j=0;j<w;j+=4)page.drawLine(j,0,j,H,pen);
   for(int j=0;j<H;j+=4)page.drawLine(0,j,w,j,pen);
   pen.setColor(0xfff2d4a1);pen.setTextAlign(Paint.Align.CENTER);pen.setTypeface(Typeface.create("serif",Typeface.ITALIC));
   String day=new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.UK).format(date);
   pen.setTextSize(zoom*(tall?56:65));
   if(pen.measureText(day)>w*.87f)pen.setTextSize(pen.getTextSize()*w*.87f/pen.measureText(day));
   page.drawText(day,w*.5f,H*.5f-zoom*(tall?542:304),pen);
   float size=Math.min(w*.37f,zoom*385);
   float bottom=H*.89f;
   pen.setColorFilter(new PorterDuffColorFilter(0xffefd29f,PorterDuff.Mode.SRC_IN));page.drawBitmap(sign,null,new RectF(w*.94f-size,bottom-size*86/290,w*.94f,bottom),pen);
   pen.setColorFilter(null);pen.setColor(0xffefba78);
   for(int j:new int[]{-1,1})page.drawCircle(w*.5f+(tall?j*29*zoom:0),H*.5f+(tall?0:(j*76+25)*zoom),zoom*(tall?9:20),pen);
  }
  void plan(long now){
   Date date=new Date(now);
   wipeCount=0;
   if(previous.length()==4&&!power.isPowerSaveMode()&&lastW==width&&lastH==height){
    old=sheet;sheet=null;
   }else old=null;
   paper(date);
   String time=new SimpleDateFormat("HHmm",Locale.UK).format(date);
   Calendar cal=Calendar.getInstance();cal.setTime(date);
   int day=cal.get(Calendar.DAY_OF_YEAR),hour=cal.get(Calendar.HOUR_OF_DAY),m=cal.get(Calendar.MINUTE);
   int[] styles={day,day+hour/10+1,day+hour+2,day+hour*6+m/10+3};
   boolean tall=H>w;
   total=0;work.clear();
   for(int i=0;i<4;i++){
    int used=0;
    for(int j=0;j<i;j++)if(time.charAt(j)==time.charAt(i))used|=1<<styles[j];
    styles[i]%=4;while((used&(1<<styles[i]))!=0)styles[i]=(styles[i]+1)%4;
    float x=w*.5f+zoom*(tall?(i%2==0?-398:43):new int[]{-859,-447,92,504}[i]);
    float y=H*.5f+zoom*(tall?(i<2?-467:34):-195);
    if(old!=null&&previous.charAt(i)!=time.charAt(i))wipes[wipeCount++]=i;
    Stroke[] art=data[styles[i]*10+time.charAt(i)-48];
    for(Stroke s:art){
     Mark mark=new Mark(s,x,y,total);
     if(previous.length()==4&&previous.charAt(i)==time.charAt(i))paint(mark,s.n-1);
     else{work.add(mark);total=mark.end;}
    }
   }
   previous=time;minute=now/60000;started=SystemClock.uptimeMillis();
  }
  final Random grains=new Random(142);
  final float[] points=new float[2048];
  void paint(Mark m,int stop){
   if(stop<=m.done)return;
   float[] a=m.s.xy;
   page.save();page.translate(m.x,m.y);page.scale(zoom,zoom);
   pen.setAntiAlias(false);pen.setStrokeWidth(2.25f);
   int rgb=m.s.color;
   for(int tone=0;tone<5;tone++){
    float f=.55f+tone*.21f;
    pen.setColor(Color.rgb(Math.min(255,(int)(Color.red(rgb)*f)),Math.min(255,(int)(Color.green(rgb)*f)),Math.min(255,(int)(Color.blue(rgb)*f))));
    int count=0;
    for(int j=m.done;j<stop;j++){
     int k=j*4;float r=a[k+2],dx=(float)Math.cos(a[k+3]),dy=(float)Math.sin(a[k+3]);
     for(int q=0;q<.48f*r+1;q++){
      float l=grains.nextFloat()*3-1.5f,v=(grains.nextFloat()*2-1)*r+(grains.nextFloat()-.5f)*(grains.nextFloat()<.04?20:3);
      points[count++]=a[k]+dx*l-dy*v;points[count++]=a[k+1]+dy*l+dx*v;
      if(count==points.length){page.drawPoints(points,pen);count=0;}
     }
    }
    if(count>0)page.drawPoints(points,0,count,pen);
   }
   page.restore();pen.setAntiAlias(true);pen.setStrokeWidth(0);m.done=stop;
  }
  void pour(Canvas c,Mark m){
   int k=m.done*4;float[] a=m.s.xy;
   c.save();c.translate(m.x+a[k]*zoom,m.y+a[k+1]*zoom);c.scale(zoom,zoom);
   pen.setColor(m.s.color);
   for(int j=0;j<170;j++){
    float v=grains.nextFloat();pen.setAlpha((int)(255*(1-v)));
    c.drawCircle(v*35+(grains.nextFloat()-.5f)*(6+a[k+2]*(float)Math.pow(1-v,5)),v*-170,1.5f,pen);
   }
   pen.setAlpha(255);c.restore();
  }
  void wipe(Canvas c,float progress){
   boolean tall=H>w;
   for(int j=0;j<wipeCount;j++){
    int i=wipes[j];
    float x=w*.5f+zoom*(tall?(i%2==0?-398:43):new int[]{-859,-447,92,504}[i]);
    float y=H*.5f+zoom*(tall?(i<2?-467:34):-195);
    float edge=x+zoom*(progress*560-40);
    c.save();c.clipRect(Math.max(edge,x-14*zoom),y-20*zoom,x+370*zoom,y+470*zoom);
    c.drawBitmap(old,0,0,null);c.restore();
    Random random=new Random(i);
    for(int n=0;n<4500;n++){
     float u=random.nextFloat()*365-10,v=random.nextFloat()*460-10;
     float age=(edge-x-u*zoom)/(130*zoom);
     if(age<=0||age>=1)continue;
     int px=(int)(x+u*zoom),py=(int)(y+v*zoom);
     if(px<0||py<0||px>=w||py>=H)continue;
     int color=old.getPixel(px,py);
     if(Color.red(color)+Color.green(color)<100)continue;
     pen.setColor(color);pen.setAlpha((int)(255*(1-age)));
     c.drawCircle(px+zoom*age*(180+u%170),py+zoom*age*(float)Math.sin(v*.11+u)*66,2*zoom,pen);
    }
    pen.setAlpha(255);
   }
  }
  public void run(){
   if(!running())return;
   try{if(data==null)load();}catch(IOException e){android.util.Log.e("SandClock","assets",e);return;}
   long now=System.currentTimeMillis();
   if(now/60000!=minute||lastW!=width||lastH!=height)plan(now);
   float progress=power.isPowerSaveMode()?1:Math.min(1,(SystemClock.uptimeMillis()-started)/10000f);
   float wash=wipeCount>0?.15f:0;
   boolean wiping=old!=null&&progress<wash;
   if(!wiping)old=null;
   int cursor=progress==1?total:(int)(Math.max(0,(progress-wash)/(1-wash))*total);
   Mark active=null;
   for(Mark mark:work){
    if(cursor<mark.start)break;
    int end=mark.s.n-1;
    if(cursor<mark.end){active=mark;end=(int)(end*((cursor-mark.start)/(float)(mark.end-mark.start)));}
    paint(mark,end);
    if(active!=null)break;
   }
   if(!running())return;
   SurfaceHolder holder=getSurfaceHolder();
   Canvas c=null;
   try{
    c=holder.lockCanvas();
    if(c!=null){
     c.save();c.scale(c.getWidth()/(float)w,c.getHeight()/(float)H);
     c.drawBitmap(sheet,0,0,null);if(wiping)wipe(c,progress/wash);else if(active!=null)pour(c,active);
     c.restore();
    }
   }finally{if(c!=null)holder.unlockCanvasAndPost(c);}
   if(running()){
    long delay=60000-System.currentTimeMillis()%60000;
    if(minute!=System.currentTimeMillis()/60000)delay=1;
    h.removeCallbacks(this);
    h.postDelayed(this,progress<1||c==null?Math.min(55,delay):delay);
   }
  }
 }
}
