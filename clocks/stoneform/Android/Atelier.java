package art.hideto.stoneformclock;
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
  int[][] order=new int[10][160000],rim=new int[10][160000],tex=new int[2][160000];
  int[] buffer=new int[464*432],lastKey={-1,-1,-1,-1};
  Bitmap[] figures=new Bitmap[4];float[][] paths=new float[10][];Bitmap tool;
  void load()throws Exception{
   for(int i=0;i<2;i++){
    Bitmap scaled=Bitmap.createScaledBitmap(image("tile"+i+".webp"),400,400,true);
    scaled.getPixels(tex[i],0,400,0,0,400,400);
   }
   try(Scanner in=new Scanner(getAssets().open("routes.json"),"UTF-8")){
    JSONArray all=new JSONArray(in.useDelimiter("\\A").next());
    for(int i=0;i<10;i++){
     Bitmap map=image("shape"+i+".png");
     map.getPixels(order[i],0,400,0,0,400,400);
     for(int j=0;j<160000;j++){
      rim[i][j]=order[i][j]&255;order[i][j]=(order[i][j]>>>8)&65535;
     }
     JSONArray route=all.getJSONArray(i);float[] line=paths[i]=new float[route.length()*3];
     for(int k=0;k<line.length;k++)line[k]=(float)route.getJSONArray(k/3).getDouble(k%3);
    }
   }
   tool=image("tool.png");
  }
  int channel(int c,float l){return Math.min(255,Math.max(0,(int)((c&255)*l)));}
  Bitmap sculpt(int slot,int d,int k){
   int token=d*65536+k;
   if(lastKey[slot]==token)return figures[slot];
   if(figures[slot]==null)figures[slot]=Bitmap.createBitmap(464,432,Bitmap.Config.ARGB_8888);
   lastKey[slot]=token;Arrays.fill(buffer,0);
   int[] O=order[d],R=rim[d],T=tex[slot%2];
   float blend=Math.min(1,k/(paths[d].length*.35f/3));
   for(int row=0;row<546;row++){
    int last=-100,edge=0;float wall=0;
    for(int x=0;x<454;x++){
     int y=row-x/3,i=y*400+x;
     if(y< -24||y>=408)continue;
     float L;int t;
     if(x<400&&y>=0&&y<400&&O[i]>k){
      last=x;edge=i;
      int rx=(O[i+5]>k?1:0)-(O[i-5]>k?1:0),ry=(O[i+2000]>k?1:0)-(O[i-2000]>k?1:0);
      wall=.55f+.29f*ry+.08f*rx;
      L=1.05f+.00043f*(200-y)+.00032f*(200-x);
      if(R[i]<132&&R[i]>0&&(O[i-15]<=k||O[i+15]<=k||O[i-6000]<=k||O[i+6000]<=k||O[i+4010]<=k||O[i-4010]<=k||O[i+3990]<=k||O[i-3990]<=k)){
       float nx=(R[i+1]-R[i-1])/20f,ny=(R[i+400]-R[i-400])/20f;
       L+=blend*Math.min(1,(132-R[i])/48f)*(.33f*nx+.42f*ny-.18f);
      }else L+=.22f*rx+.29f*ry;
      t=i;
     }else if(x-last<=54){
      int z=x-last;
      L=wall*(1.06f-z*.005f)+(z==1?.09f:0);
      if(x<395&&y>1&&y<399&&O[i+5]>k)L*=.68f;
      t=wood?edge:Math.max(0,edge-z*2);
      if(wood)L+=.049*Math.sin(.4*z+edge*.13)+.04*Math.cos(z*.11+edge*.007);
     }else continue;
     int v=T[t];
     buffer[(y+24)*464+x+4]=Color.rgb(channel(v>>16,L),channel(v>>8,L),channel(v,L));
    }
   }
   figures[slot].setPixels(buffer,0,464,0,0,464,432);return figures[slot];
  }
  String fmt(String f,long t){return new java.text.SimpleDateFormat(f,Locale.UK).format(new Date(t)).toUpperCase(Locale.UK);}
  void text(Canvas c,String s,float y,float size,int color){
   pen.setTextSize(size);pen.setTextAlign(Paint.Align.CENTER);pen.setTypeface(Typeface.SERIF);pen.setColor(color);
   c.drawText(s,0,y,pen);
  }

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
   int sum=0;
   for(int i=0;i<4;i++)if(old.charAt(i)!=time.charAt(i))sum+=paths[time.charAt(i)-48].length/3;
   float cursor=(sec-2)/56.5f*sum,tx=0,ty=0,angle=0;boolean active=false;
   for(int i=0;i<4;i++){
    float x=tall?(i%2==0?-177:177):new int[]{-560,-208,208,560}[i],y=tall?(i<2?-185:185):0;
    boolean change=time.charAt(i)!=old.charAt(i),prior=change&&sec<.92f;
    int d=(prior?old:time).charAt(i)-48,n=paths[d].length/3;
    int k=prior||!change||sec>=60?n:Math.min(n,Math.max(0,(int)cursor));
    c.save();c.translate(x,y+10);
    pen.setColor(0x65000000);c.drawOval(-110,118,110,138,pen);
    pen.setAlpha(255);
    if(change&&sec<1.84f){
     double f=Math.PI*sec/1.84;
     pen.setAlpha((int)(255*Math.abs(Math.cos(f))));
     c.translate(0,(prior?80:-80)*(float)Math.sin(f));
    }
    c.drawBitmap(sculpt(i,d,k),null,new RectF(-177,-165,171,159),pen);c.restore();
    if(change&&cursor>=0&&cursor<n){
     active=true;float[] pts=paths[d];
     tx=x+(pts[3*k]-232)*.75f;ty=y+(pts[3*k+1]-196)*.75f+10;
     angle=(float)Math.toDegrees(pts[3*k+2])+90;
    }
    if(change)cursor-=n;
   }
   if(active){
    pen.setAlpha(255);c.save();c.translate(tx,ty);c.rotate(angle);c.scale(.7f,.7f);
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
