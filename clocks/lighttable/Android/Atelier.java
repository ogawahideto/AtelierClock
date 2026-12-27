package art.hideto.lighttable;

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
  final HandlerThread thread=new HandlerThread("LightTable",android.os.Process.THREAD_PRIORITY_BACKGROUND);
  Handler h;
  PowerManager power;
  volatile boolean visible,ready,alive=true;
  volatile int width,height;
  Stroke[][] data;
  Bitmap hand,sheet,sign,old;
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
   try(InputStream in=getAssets().open("hand.png")){hand=BitmapFactory.decodeStream(in);}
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
   pen.setShader(new RadialGradient(w*.47f,H*.39f,Math.max(w,H)*.78f,0xffad6d36,0xff311508,Shader.TileMode.CLAMP));
   page.drawRect(0,0,w,H,pen);pen.setShader(null);
   Random grain=new Random(121);
   for(int k=0;k<2;k++){
    pen.setColor(k==0?0x45331406:0x3afbe2a7);
    pen.setStrokeWidth(1.4f);
    float[] pts=new float[2048];
    for(int batch=0;batch<w*H/15000;batch++){
     for(int j=0;j<pts.length;j+=2){pts[j]=grain.nextFloat()*w;pts[j+1]=grain.nextFloat()*H;}
     page.drawPoints(pts,pen);
    }
   }
   pen.setStrokeWidth(0);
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
  void paint(Mark m,int stop){
   if(stop<=m.done)return;
   float[] a=m.s.xy;
   page.save();page.translate(m.x,m.y);page.scale(zoom,zoom);
   for(int i=m.done;i<=stop;i++){
    int k=i*4;float x=a[k],y=a[k+1],r=a[k+2];
    if(r<.3f)continue;
    pen.setColor(0xffffe3a0);page.drawCircle(x,y,r,pen);
    pen.setColor(0xfffff3c9);page.drawCircle(x-1,y-1,r*.8f,pen);
    float dx=(float)Math.sin(a[k+3]),dy=-(float)Math.cos(a[k+3]);
    for(int j=0;j<13;j++){
     float v=(j%2==0?1:-1)*(r*(.92f+grains.nextFloat()*.34f)+grains.nextFloat()*3);
     pen.setColor(0x6732190c);page.drawCircle(x+dx*v,y+dy*v,1.7f,pen);
    }
   }
   page.restore();pen.setAlpha(255);m.done=stop;
  }
  void finger(Canvas c,float x,float y){
   c.save();c.translate(x,y);c.scale(zoom,zoom);c.rotate(-16);
   c.drawBitmap(hand,-170,-36,pen);c.restore();
  }
  void wipe(Canvas c,float progress){
   boolean tall=H>w;
   for(int j=0;j<wipeCount;j++){
    int i=wipes[j];
    float x=w*.5f+zoom*(tall?(i%2==0?-398:43):new int[]{-859,-447,92,504}[i]);
    float y=H*.5f+zoom*(tall?(i<2?-467:34):-195);
    float u=progress*wipeCount-j;
    if(u>=1)continue;
    float edge=y+zoom*(Math.max(0,u)*540-55);
    c.save();c.clipRect(x-11*zoom,edge,x+365*zoom,y+480*zoom);c.drawBitmap(old,0,0,null);c.restore();
    if(u>=0)finger(c,x+132*zoom,edge-180*zoom);
   }
  }
  public void run(){
   if(!running())return;
   try{if(data==null)load();}catch(IOException e){android.util.Log.e("LightTable","assets",e);return;}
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
     c.drawBitmap(sheet,0,0,null);if(wiping)wipe(c,progress/wash);else if(active!=null)finger(c,active.x+zoom*active.s.xy[4*active.done],active.y+zoom*active.s.xy[4*active.done+1]);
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
