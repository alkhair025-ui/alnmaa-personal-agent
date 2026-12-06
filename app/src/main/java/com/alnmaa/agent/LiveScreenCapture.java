package com.alnmaa.agent;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.io.ByteArrayOutputStream;

/** Explicit, revocable projection; no files or retained frames. */
final class LiveScreenCapture {
 interface Sink {
  boolean canSend();
  void send(byte[] jpeg);
  void stopped();
 }
 private final Context context;
 private final Sink sink;
 private final Handler main=new Handler(Looper.getMainLooper());
 private final HandlerThread worker=new HandlerThread("alnmaa-screen-frames");
 private Handler frames;
 private MediaProjection projection;
 private VirtualDisplay display;
 private ImageReader reader;
 private int dpi,width,height;
 private long lastFrame;
 private volatile boolean active;
 private final MediaProjection.Callback callback=new MediaProjection.Callback(){
  @Override public void onStop(){close();sink.stopped();}
  @Override public void onCapturedContentResize(int w,int h){
   if(active)try{resize(w,h);}catch(RuntimeException e){close();sink.stopped();}
  }
 };
 LiveScreenCapture(Context context,Sink sink){this.context=context;this.sink=sink;}
 @SuppressWarnings("deprecation")
 boolean start(Intent grant){
  try{
   worker.start();frames=new Handler(worker.getLooper());
   MediaProjectionManager manager=context.getSystemService(MediaProjectionManager.class);
   if(manager==null||grant==null){close();return false;}
   projection=manager.getMediaProjection(Activity.RESULT_OK,grant);
   if(projection==null){close();return false;}
   projection.registerCallback(callback,main);
   DisplayMetrics m=new DisplayMetrics();
   WindowManager wm=context.getSystemService(WindowManager.class);
   if(wm==null){close();return false;}
   wm.getDefaultDisplay().getRealMetrics(m);dpi=m.densityDpi;
   Point p=dimensions(m.widthPixels,m.heightPixels);
   width=p.x;height=p.y;
   reader=newReader(width,height);
   active=true;
   display=projection.createVirtualDisplay("Alnmaa Live screen",width,height,dpi,
    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,main);
   if(display==null){close();return false;}
   return true;
  }catch(RuntimeException e){close();return false;}
 }
 private static Point dimensions(int w,int h){
  if(w<=0||h<=0)throw new IllegalArgumentException("size");
  double scale=Math.min(1.0,1024.0/Math.max(w,h));
  return new Point(Math.max(2,(int)(w*scale)),Math.max(2,(int)(h*scale)));
 }
 private ImageReader newReader(int w,int h){
  ImageReader r=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
  r.setOnImageAvailableListener(this::frame,frames);return r;
 }
 private synchronized void resize(int w,int h){
  if(!active||display==null)return;
  Point p=dimensions(w,h);
  if(width==p.x&&height==p.y)return;
  ImageReader next=newReader(p.x,p.y);
  try{
   display.resize(p.x,p.y,dpi);display.setSurface(next.getSurface());
  }catch(RuntimeException e){next.close();throw e;}
  ImageReader old=reader;reader=next;width=p.x;height=p.y;
  if(old!=null){old.setOnImageAvailableListener(null,null);old.close();}
 }
 private synchronized void frame(ImageReader source){
  if(!active||source!=reader)return;
  try(Image image=source.acquireLatestImage()){
   if(image==null)return;
   long now=SystemClock.elapsedRealtime();
   if(now-lastFrame<1000||!sink.canSend())return;
   lastFrame=now;
   Image.Plane plane=image.getPlanes()[0];
   int w=image.getWidth(),h=image.getHeight(),pixel=plane.getPixelStride();
   if(pixel!=4||plane.getRowStride()<w*pixel||plane.getRowStride()%pixel!=0)return;
   Bitmap buffer=null,cropped=null;
   try{
    java.nio.ByteBuffer pixels=plane.getBuffer().duplicate();
    int base=pixels.position(),row=plane.getRowStride(),rowBytes=w*4;
    if(pixels.remaining()<(long)(h-1)*row+rowBytes)return;
    // Some ImageReader implementations omit padding after the final row.
    java.nio.ByteBuffer packed=java.nio.ByteBuffer.allocate(rowBytes*h);
    for(int y=0;y<h;y++){
     pixels.limit(pixels.capacity());
     pixels.position(base+y*row);
     pixels.limit(base+y*row+rowBytes);
     packed.put(pixels);
    }
    packed.flip();
    buffer=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
    buffer.copyPixelsFromBuffer(packed);
    cropped=buffer;
    ByteArrayOutputStream out=new ByteArrayOutputStream(32768);
    for(int quality:new int[]{65,45,30}){
     out.reset();if(!cropped.compress(Bitmap.CompressFormat.JPEG,quality,out))return;
     if(out.size()<=48000){
      if(active&&sink.canSend())sink.send(out.toByteArray());
      return;
     }
    }
   }finally{
    if(cropped!=null&&cropped!=buffer)cropped.recycle();
    if(buffer!=null)buffer.recycle();
   }
  }catch(RuntimeException ignored){/* No screen content is logged. */}
 }
 boolean isActive(){return active;}
 synchronized void close(){
  active=false;
  if(display!=null){try{display.release();}catch(RuntimeException ignored){}display=null;}
  if(reader!=null){try{reader.setOnImageAvailableListener(null,null);reader.close();}catch(RuntimeException ignored){}reader=null;}
  if(projection!=null){
   try{projection.unregisterCallback(callback);projection.stop();}catch(RuntimeException ignored){}projection=null;
  }
  worker.quitSafely();
 }
}
