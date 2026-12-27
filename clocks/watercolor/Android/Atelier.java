package art.hideto.watercolor;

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
  final HandlerThread thread=new HandlerThread("Atelier",android.os.Process.THREAD_PRIORITY_BACKGROUND);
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
   pen.setShader(new RadialGradient(w*.47f,H*.39f,Math.max(w,H)*.78f,0xfffffefa,0xfffaf9f2,Shader.TileMode.CLAMP));
   page.drawRect(0,0,w,H,pen);pen.setShader(null);
   Random random=new Random(42);
   for(int k=0;k<4;k++){
    float radius=Math.min(w,H)*.33f,X=k%2*w,Y=k/2*H;
    int pigment=new int[]{0x5284c5ce,0x3affb978,0x42f59f90,0x5293cec0}[k];
    pen.setShader(new RadialGradient(X,Y,radius*1.35f,pigment,pigment&0xffffff,Shader.TileMode.CLAMP));
    page.drawRect(0,0,w,H,pen);pen.setShader(null);
    for(int j=0;j<65;j++){
     float x=X+radius*(random.nextFloat()-.5f)*2,y=Y+radius*(random.nextFloat()-.5f)*2;
     pen.setColor(j<12?(pigment&0xffffff)|0x09000000:pigment);
     page.drawCircle(x,y,radius*(j<12?.45f:.018f)*random.nextFloat(),pen);
    }
   }
   pen.setColor(0x07573623);
   for(int j=0;j<w;j+=4)page.drawLine(j,0,j,H,pen);
   for(int j=0;j<H;j+=4)page.drawLine(0,j,w,j,pen);
   pen.setColor(0xff325974);pen.setTextAlign(Paint.Align.CENTER);pen.setTypeface(Typeface.create("serif",Typeface.ITALIC));
   String day=new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.UK).format(date);
   pen.setTextSize(zoom*(tall?56:65));
   if(pen.measureText(day)>w*.87f)pen.setTextSize(pen.getTextSize()*w*.87f/pen.measureText(day));
   page.drawText(day,w*.5f,H*.5f-zoom*(tall?542:304),pen);
   float size=Math.min(w*.37f,zoom*385);
   float bottom=H*.89f;
   page.drawBitmap(sign,null,new RectF(w*.94f-size,bottom-size*86/290,w*.94f,bottom),pen);
   pen.setColor(0xff438898);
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
  final Path ribbon=new Path();
  void paint(Mark m,int stop){
   if(stop<=m.done)return;
   float[] a=m.s.xy;
   page.save();page.translate(m.x,m.y);page.scale(zoom,zoom);
   pen.setStyle(Paint.Style.FILL);
   boolean highlight=m.s.color==0xfffffef5;
   if(!highlight)pen.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DARKEN));
   for(int band=-1;band<5;band++){
    float offset=band<0?-1.12f:band==0?-.96f:band==1?-.8f:band==2?.82f:band==3?-.99f:.1f;
    ribbon.rewind();
    for(int side=0;side<2;side++){
     for(int t=m.done;t<=stop;t++){
      int k=4*(side==0?t:stop-t+m.done);
      float r=a[k+2]*(offset+side*(band<0?2.24f:band==0?1.92f:band==1?1.37f:band==4?.68f:.17f)+.057f*(float)Math.sin(k*1.213+band));
      float x=a[k]-(float)Math.sin(a[k+3])*r,y=a[k+1]+(float)Math.cos(a[k+3])*r;
      if(side==0&&t==m.done)ribbon.moveTo(x,y);else ribbon.lineTo(x,y);
     }
    }
    ribbon.close();
    pen.setColor(m.s.color);
    pen.setAlpha(highlight?208:band<0?16:band==0?77:band==1?41:band==4?18:48);
    page.drawPath(ribbon,pen);
   }
   pen.setXfermode(null);pen.setAlpha(255);page.restore();m.done=stop;
  }
  void brush(Canvas c,Mark m){
   int k=m.done*4;float[] a=m.s.xy;
   c.save();c.translate(m.x+a[k]*zoom,m.y+a[k+1]*zoom);c.scale(zoom,zoom);
   c.rotate((float)Math.toDegrees(a[k+3])-90);
   pen.setShader(new LinearGradient(-12,0,12,0,new int[]{0xff311815,0xffae653c,0xff48251c},null,Shader.TileMode.CLAMP));
   c.drawRoundRect(-12,57,12,328,11,11,pen);
   pen.setShader(new LinearGradient(-17,0,17,0,new int[]{0xff705334,0xfff9ebbf,0xff634e3b},null,Shader.TileMode.CLAMP));
   c.drawRect(-17,49,17,99,pen);
   pen.setShader(new LinearGradient(0,0,0,50,new int[]{m.s.color,0xffbb834e,0xff69452d},null,Shader.TileMode.CLAMP));
   Path tip=new Path();tip.moveTo(-a[k+2]*.28f,0);tip.lineTo(a[k+2]*.28f,0);tip.lineTo(17,50);tip.lineTo(-17,50);tip.close();c.drawPath(tip,pen);
   pen.setShader(null);c.restore();
  }
  void wipe(Canvas c,float progress){
   boolean tall=H>w;
   float pass=progress*wipeCount*5;
   for(int j=0;j<wipeCount;j++){
    int i=wipes[j];
    float x=w*.5f+zoom*(tall?(i%2==0?-398:43):new int[]{-859,-447,92,504}[i]);
    float y=H*.5f+zoom*(tall?(i<2?-467:34):-195);
    for(int row=0;row<5;row++){
     float part=pass-j*5-row;
     if(part>=1)continue;
     float left=x+zoom*(-6+Math.max(0,part)*367);
     float top=y+zoom*(row*90-6);
     c.save();c.clipRect(left,top,x+361*zoom,top+91*zoom);
     c.drawBitmap(old,0,0,null);c.restore();
     if(part>=0){
      c.save();c.translate(left,top+45*zoom);c.scale(zoom,zoom);
      pen.setColor(0xff246579);c.drawRoundRect(70,-11,300,11,10,10,pen);
      pen.setColor(0xffb49761);c.drawRect(49,-29,95,29,pen);
      pen.setShader(new LinearGradient(0,0,52,0,0xfff7e9cd,0xff996535,Shader.TileMode.CLAMP));
      c.drawRect(0,-45,52,45,pen);pen.setShader(null);c.restore();
     }
    }
   }
  }
  public void run(){
   if(!running())return;
   try{if(data==null)load();}catch(IOException e){android.util.Log.e("Atelier","assets",e);return;}
   long now=System.currentTimeMillis();
   if(now/60000!=minute||lastW!=width||lastH!=height)plan(now);
   float progress=power.isPowerSaveMode()?1:Math.min(1,(SystemClock.uptimeMillis()-started)/10000f);
   float wash=.09f*wipeCount;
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
     c.drawBitmap(sheet,0,0,null);if(wiping)wipe(c,progress/wash);else if(active!=null)brush(c,active);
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
