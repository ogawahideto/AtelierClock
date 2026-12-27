package art.hideto.stoneformclock;
import android.app.*;
import android.content.*;
public class Start extends Activity {
 protected void onCreate(android.os.Bundle state){
  super.onCreate(state);
  try{
   startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
    .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,new ComponentName(this,Atelier.class)));
  }catch(ActivityNotFoundException e){
   try{startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));}
   catch(ActivityNotFoundException ex){android.widget.Toast.makeText(this,"設定の壁紙一覧から「石の立体彫刻時計」を選んでください",1).show();}
  }
  finish();
 }
}
