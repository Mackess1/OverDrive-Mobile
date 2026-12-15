package com.overdrive.remote.alive;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import com.overdrive.remote.api.CarSnapshot;
public final class TestSlot {
    public static void apply(ImageView photo, CarSnapshot snapshot, View mirror) {
        if(photo==null || !(photo.getParent() instanceof ViewGroup)) return;
        ViewGroup host=(ViewGroup)photo.getParent();
        if(!(host instanceof VehicleStage)){
            int at=host.indexOfChild(photo);
            ViewGroup.LayoutParams layout=photo.getLayoutParams();
            host.removeViewAt(at);
            host.addView(new VehicleStage(photo),at,layout);
        }
        VehicleStage.bind(photo,snapshot,mirror);
    }
    public static int left(ImageView v){return v.getParent() instanceof VehicleStage ? ((View)v.getParent()).getLeft():v.getLeft();}
    public static int top(ImageView v){return v.getParent() instanceof VehicleStage ? ((View)v.getParent()).getTop():v.getTop();}
}
