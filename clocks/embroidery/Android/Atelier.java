package art.hideto.embroideryclock;
import android.graphics.*;
import android.os.*;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import android.webkit.*;
import android.util.Base64;

public class Atelier extends WallpaperService {
 public Engine onCreateEngine(){return new Clock();}
 class Clock extends Engine implements Runnable {
  final Handler handler=new Handler(Looper.getMainLooper());
  final PowerManager power=getSystemService(PowerManager.class);
  final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
  WebView web;
  boolean visible,ready,busy;
  int width,height;
  Bitmap frame;
  public void onCreate(SurfaceHolder holder){
   super.onCreate(holder);
   setOffsetNotificationsEnabled(false);
   web=new WebView(Atelier.this);
   web.getSettings().setJavaScriptEnabled(true);
   web.getSettings().setBlockNetworkLoads(true);
   web.setWebViewClient(new WebViewClient(){
    public void onPageFinished(WebView v,String url){
     ready=true;
     wake();
    }
   });
   web.loadUrl("file:///android_asset/index.html");
  }
  boolean active(){return visible && ready && width>0 && height>0 && web!=null;}
  void wake(){
   handler.removeCallbacks(this);
   if(active()&&!busy) handler.post(this);
  }
  public void onVisibilityChanged(boolean v){visible=v;wake();}
  public void onSurfaceChanged(SurfaceHolder h,int format,int w,int y){
   super.onSurfaceChanged(h,format,w,y);
   width=w;height=y;wake();
  }
  public void onSurfaceDestroyed(SurfaceHolder holder){
   width=height=0;wake();super.onSurfaceDestroyed(holder);
  }
  public void run(){
   if(!active()||busy)return;
   busy=true;
   final int w=width,h=height;
   final long start=SystemClock.uptimeMillis();
   // Read the canvas directly. An unattached WebView may skip compositor frames.
   web.evaluateJavascript("render("+w+","+h+")",new ValueCallback<String>(){public void onReceiveValue(String value){
    busy=false;
    if(!active())return;
    if(w!=width||h!=height){wake();return;}
    if(value!=null && value.length()>100){
     byte[] data=Base64.decode(value.substring(1,value.length()-1),Base64.DEFAULT);
     BitmapFactory.Options options=new BitmapFactory.Options();
     options.inMutable=true;
     options.inBitmap=frame;
     try{frame=BitmapFactory.decodeByteArray(data,0,data.length,options);}
     catch(IllegalArgumentException sizeChanged){
      options.inBitmap=null;
      frame=BitmapFactory.decodeByteArray(data,0,data.length,options);
     }
     if(frame!=null){
      SurfaceHolder holder=getSurfaceHolder();
      Canvas c=holder.lockCanvas();
      if(c!=null)try{
       c.drawBitmap(frame,null,new Rect(0,0,c.getWidth(),c.getHeight()),paint);
      }finally{holder.unlockCanvasAndPost(c);}
     }
    }
    handler.postAtTime(Clock.this,Math.max(SystemClock.uptimeMillis()+40,start+(power.isPowerSaveMode()?1000:200)));
   }
   });
  }
  public void onDestroy(){
   handler.removeCallbacks(this);
   web.destroy();web=null;frame=null;
   super.onDestroy();
  }
 }
}
