# Generate compile-only declarations for the 3.6.2 binary. Never include these in the APK.
from pathlib import Path
import sys,shutil,re
app=Path(sys.argv[1])
p=Path(__file__).resolve().parent.parent
root=app.parent/'v4stubs'
def stub(qual,code):
    package,name=qual.rsplit('.',1)
    file=root/(qual.replace('.','/')+'.java')
    file.parent.mkdir(parents=True,exist_ok=True)
    file.write_text('package '+package+';\n'+code,encoding='utf8')
base='com.overdrive.remote.'
def android(name,code):
    stub(base+name,'import com.overdrive.remote.*; import com.overdrive.remote.ux.Page; import android.content.Context; import com.overdrive.remote.api.CarSnapshot; import kotlin.jvm.functions.Function2; '+code)
stub('kotlin.Unit','public final class Unit{public static Unit INSTANCE;}')
stub('kotlin.jvm.functions.Function2','public interface Function2<A,B,R>{R invoke(A a,B b);}')
android('MainActivity','public class MainActivity extends android.app.Activity {public native void push(Page p); public native void selectTab(int i); public native void openLive(int i);}')
stub('kotlin.jvm.functions.Function1','public interface Function1<A,R>{R invoke(A a);}')
android('api.Api','public class Api { public native android.graphics.Bitmap getBitmap(String path,int size); }')
android('ux.Page','public abstract class Page {public Page(MainActivity a){} public native void bg(kotlin.jvm.functions.Function1 work,Function2 cb); public native void push(Page p);public native void get(String path, Function2<org.json.JSONObject,String,kotlin.Unit> cb); public native void destroy();}')
android('VehicleProfile','public class VehicleProfile{public static VehicleProfile INSTANCE;public native String name(Context c);}')
android('CarRepo','public class CarRepo{public static CarRepo INSTANCE;public native void refresh(Context c,Function2<CarSnapshot,Exception,kotlin.Unit> f);}')
android('api.CarSnapshot','''public class CarSnapshot{
public native long getUpdatedAt(); public native Integer getRangeKm();public native Double getSoc();public native int getLockOverall(); public native boolean getAcOn();public native boolean getAccOn();public native boolean getAnyWindowOpen();public native java.util.Map getWindowsPercent();public native Double getInsideTempC();public native boolean getCharging();public native double getChargingKw();public native boolean getSentryRecording();public native boolean getSentryActive();public native boolean getSentryEnabled();public native java.util.List<Tyre> getTyres(); public static class Tyre {public native String getName();public native Double getKPa();public native Double getPsi();}}''')
android('alive.ClipPlayer','public class ClipPlayer {public static native void note(org.json.JSONObject clip);}')
android('alive.Car','public class Car {static native android.graphics.Bitmap snapshot(Context c);static native android.graphics.Bitmap top(Context c);public static native android.graphics.Bitmap image(Context c);}')
android('alive.Th','public class Th {public static int ACCENT;}')
android('alive.Tr','public class Tr {public static native String ts(String s);}')
for n in ['pages.ConfigPage','pages.AutomationsPage','pages.TripsPage','pages.ChargingPage','alive.FindCarPage']:
 name=n.split('.')[-1];android(n,f'public class {name} extends Page {{public {name}(MainActivity a){{super(a);}}}}')
android('pages.MorePageKt','public class MorePageKt {public static native ConfigPage BatteryPage(MainActivity a);public static native ConfigPage SentryPage(MainActivity a);}')
def patch(path,old,new):
 s=path.read_text(encoding='utf8')
 if new in s:return
 assert s.count(old)==1,(path,old)
 path.write_text(s.replace(old,new),encoding='utf8')
q=app/'smali_classes3/com/overdrive/remote/alive'
method='Lcom/overdrive/remote/alive/MobileFour;->'
for name,sig,ins in [('Pop','static install(Landroid/view/View;)V','    invoke-static {p0}, '+method+'install(Landroid/view/View;)V'),('Sty','public static set(Landroid/content/Context;I)V','    invoke-static {p0}, '+method+'clearHome(Landroid/content/Context;)V'),('Sty','public static home(Lcom/overdrive/remote/MainActivity;)Lcom/overdrive/remote/ux/Page;','    invoke-static {p0}, '+method+'home(Lcom/overdrive/remote/MainActivity;)Lcom/overdrive/remote/ux/Page;\n    move-result-object v0\n    if-eqz v0, :original_home\n    return-object v0\n    :original_home')]:
 path=q/(name+'.smali')
 mark=re.search(re.escape('.method '+sig)+r'\s+\.locals \d+',path.read_text()).group()
 patch(path,mark,mark+'\n'+ins)
# The popup belongs to the final child, including when the bar is rebuilt.
mark='    invoke-virtual {v0, v2}, Landroid/view/ViewGroup;->getChildAt(I)Landroid/view/View;'
patch(q/'Pop.smali',mark,'    add-int/lit8 v2, v1, -0x1\n'+mark)
mark='    invoke-static {v0}, Lcom/overdrive/remote/alive/Sty;->get(Landroid/content/Context;)I\n\n    move-result v6'
patch(q/'StylePage.smali',mark,mark+'\n\n    invoke-static {v5}, '+method+'styles(Landroid/widget/LinearLayout;)V')
mark='    invoke-virtual {p0}, Lcom/overdrive/remote/ux/ScrollPage;->compose()V'
patch(app/'smali_classes2/com/overdrive/remote/ux/ScrollPage.smali',mark,mark+'\n\n    invoke-static {p0, v1}, '+method+'features(Ljava/lang/Object;Landroid/view/View;)V')
patch(app/'apktool.yml','versionCode: 46','versionCode: 49')
patch(app/'apktool.yml','versionName: 3.6.2','versionName: 4.0.0-alpha.3')
shutil.copytree(p/'assets/v4',app/'assets/v4',dirs_exist_ok=True)

mark='    aget-object v4, v4, v5'
patch(q/'ThemePage.smali',mark,mark+'\n\n    iget-object v5, p0, Lcom/overdrive/remote/alive/ThemePage;->act:Lcom/overdrive/remote/MainActivity;\n\n    invoke-static {v5, v4}, '+method+'styleName(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;\n\n    move-result-object v4')
mark='    invoke-static {v5}, '+method+'styles(Landroid/widget/LinearLayout;)V'
patch(q/'StylePage.smali',mark,mark+'\n\n    invoke-static {v0, v6}, '+method+'styleIndex(Landroid/content/Context;I)I\n\n    move-result v6')
