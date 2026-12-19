using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Media.Animation;
using System.Linq;

namespace FilmFrame {
    public sealed class LivePreview:FrameworkElement {
        public static readonly DependencyProperty SlideProperty=DependencyProperty.Register("Slide",typeof(double),typeof(LivePreview),new FrameworkPropertyMetadata(1.0,FrameworkPropertyMetadataOptions.AffectsRender));
        public static readonly DependencyProperty AdjustProperty=DependencyProperty.Register("Adjust",typeof(double),typeof(LivePreview),new FrameworkPropertyMetadata(1.0,FrameworkPropertyMetadataOptions.AffectsRender));
        public double Slide {get{return (double)GetValue(SlideProperty);}set{SetValue(SlideProperty,value);}}
        public double Adjust {get{return (double)GetValue(AdjustProperty);}set{SetValue(AdjustProperty,value);}}
        sealed class Scene {public BitmapSource Source,Frost,Stamp,Shadow;public CameraFrame.Materials Camera;public Settings Values;public CameraData Metadata;public Color[] Palette;public EditLayout Layout;public Rect ShadowBounds;}
        BitmapSource source,shadow,stamp,frost;Settings settings=Settings.Defaults(0),adjustFrom=Settings.Defaults(0);CameraData metadata=new CameraData();Color[] palette={Colors.Gray};
        CameraFrame.Materials cameraMaterials;
        string shadowKey;Rect shadowBounds;Scene oldScene;int direction=1,slideVersion;
        public string ResourceKey {get;private set;}
        public string PhotoPath {get;private set;}
        public long RenderCount {get;private set;}
        public double LastRenderMilliseconds {get;private set;}
        public Settings LastRenderedSettings {get;private set;}
        public int SlideCount,AdjustmentCount,SlideIntermediateFrames,AdjustmentIntermediateFrames;
        public BitmapSource Source {get{return source;}set{source=value;if(value==null){PhotoPath=null;ResourceKey=null;frost=stamp=null;cameraMaterials=null;oldScene=null;BeginAnimation(SlideProperty,null);Slide=1;}shadow=null;shadowKey=null;InvalidateVisual();}}
        public LivePreview(){ClipToBounds=true;RenderOptions.SetBitmapScalingMode(this,BitmapScalingMode.HighQuality);IsHitTestVisible=false;}
        public void NavigationDirection(int value){direction=value<0?-1:1;}
        static DoubleAnimation Motion(int milliseconds){return new DoubleAnimation(0,1,TimeSpan.FromMilliseconds(milliseconds)){EasingFunction=new CubicEase{EasingMode=EasingMode.EaseOut},FillBehavior=FillBehavior.HoldEnd};}
        public void SetPhoto(string path,BitmapSource image){
            if(PhotoPath!=path){if(source!=null){oldScene=CurrentScene();int ticket=++slideVersion;var anim=Motion(220);anim.Completed+=delegate{if(ticket==slideVersion)oldScene=null;};BeginAnimation(SlideProperty,anim);SlideCount++;}adjustFrom=settings.Copy();BeginAnimation(AdjustProperty,null);Adjust=1;}
            source=image;PhotoPath=path;InvalidateVisual();
        }
        internal void SetResources(string key,BitmapSource background,BitmapSource watermark,CameraData camera,Color[] colors,CameraFrame.Materials materials){ResourceKey=key;frost=background;stamp=watermark;metadata=camera;palette=colors;cameraMaterials=materials;InvalidateVisual();}
        static bool GeometryChanged(Settings a,Settings b){if(b.Mode==CameraFrame.Mode)return a.BodySize!=b.BodySize||a.BodyY!=b.BodyY;return a.ShadowEnabled!=b.ShadowEnabled||a.BorderEnabled!=b.BorderEnabled||a.Margin!=b.Margin||a.VerticalMargin!=b.VerticalMargin||a.Corner!=b.Corner||a.Border!=b.Border||a.ShadowSize!=b.ShadowSize||a.Angle!=b.Angle||a.Ratio!=b.Ratio||a.RatioLocked!=b.RatioLocked||a.WatermarkX!=b.WatermarkX||a.WatermarkY!=b.WatermarkY||a.WatermarkSize!=b.WatermarkSize;}
        public void Update(Settings values){
            bool animate=source!=null&&PhotoPath==values.SourcePath&&settings.SourcePath==values.SourcePath&&settings.Mode==values.Mode&&GeometryChanged(settings,values);
            if(animate){adjustFrom=DisplayedSettings();settings=values.Copy();BeginAnimation(AdjustProperty,Motion(140));AdjustmentCount++;}else {settings=values.Copy();if(Adjust>=.999)adjustFrom=settings.Copy();}InvalidateVisual();
        }
        static double Lerp(double a,double b,double t){return a+(b-a)*t;}
        Settings DisplayedSettings(){var a=adjustFrom;var b=settings;var s=b.Copy();double t=Adjust;s.BodySize=Lerp(a.BodySize,b.BodySize,t);s.BodyY=Lerp(a.BodyY,b.BodyY,t);s.Margin=Lerp(a.Margin,b.Margin,t);s.VerticalMargin=Lerp(a.VerticalMargin,b.VerticalMargin,t);s.Corner=Lerp(a.Corner,b.Corner,t);s.Border=Lerp(a.Border,b.Border,t);s.ShadowSize=Lerp(a.ShadowSize,b.ShadowSize,t);s.Angle=(int)Math.Round(Lerp(a.Angle,b.Angle,t));s.WatermarkX=Lerp(a.WatermarkX,b.WatermarkX,t);s.WatermarkY=Lerp(a.WatermarkY,b.WatermarkY,t);return s;}
        static EditLayout Blend(EditLayout a,EditLayout b,double t){return new EditLayout{Canvas=new System.Drawing.Size(Math.Max(1,(int)Math.Round(Lerp(a.Canvas.Width,b.Canvas.Width,t))),Math.Max(1,(int)Math.Round(Lerp(a.Canvas.Height,b.Canvas.Height,t)))),Frame=new FrameRect{X=(int)Math.Round(Lerp(a.Frame.X,b.Frame.X,t)),Y=(int)Math.Round(Lerp(a.Frame.Y,b.Frame.Y,t)),Width=Math.Max(1,(int)Math.Round(Lerp(a.Frame.Width,b.Frame.Width,t))),Height=Math.Max(1,(int)Math.Round(Lerp(a.Frame.Height,b.Frame.Height,t))),Border=(int)Math.Round(Lerp(a.Frame.Border,b.Frame.Border,t))},Unit=Lerp(a.Unit,b.Unit,t)};}
        Scene CurrentScene(){
            if(source==null)return null;var s=DisplayedSettings();var original=s.SourceWidth>0&&s.SourceHeight>0?new System.Drawing.Size(s.SourceWidth,s.SourceHeight):new System.Drawing.Size(source.PixelWidth,source.PixelHeight);
            var layout=EditorRenderer.Layout(original,settings,settings.LongEdge);if(s.Mode!=CameraFrame.Mode&&Adjust<.999)layout=Blend(EditorRenderer.Layout(original,adjustFrom,settings.LongEdge),layout,Adjust);
            if(s.Mode<2&&s.ShadowEnabled&&s.ShadowSize>0){var f=layout.Frame;string key=f.X+":"+f.Y+":"+f.Width+":"+f.Height+":"+f.Border+":"+s.LongEdge+":"+s.ShadowSize+":"+s.Angle+":"+s.Corner;if(shadowKey!=key){shadow=EditorRenderer.Shadow(layout,s,out shadowBounds);shadowKey=key;}}
            return new Scene{Source=source,Values=s,Layout=layout,Frost=frost,Camera=cameraMaterials,Stamp=stamp,Metadata=metadata,Palette=palette,Shadow=shadow,ShadowBounds=shadowBounds};
        }
        void DrawScene(DrawingContext dc,Scene scene,double offset){if(scene==null)return;var size=scene.Layout.Canvas;double scale=Math.Min(ActualWidth/size.Width,ActualHeight/size.Height);dc.PushTransform(new TranslateTransform(offset+(ActualWidth-size.Width*scale)/2,(ActualHeight-size.Height*scale)/2));dc.PushTransform(new ScaleTransform(scale,scale));EditorRenderer.Draw(dc,scene.Source,scene.Values,scene.Layout,scene.Frost,scene.Stamp,scene.Metadata,scene.Palette,scene.Shadow,scene.ShadowBounds,scene.Camera);dc.Pop();dc.Pop();}
        protected override void OnRender(DrawingContext dc){base.OnRender(dc);if(source==null||ActualWidth<=0||ActualHeight<=0)return;var watch=Stopwatch.StartNew();dc.PushClip(new RectangleGeometry(new Rect(0,0,ActualWidth,ActualHeight)));var scene=CurrentScene();if(Adjust>0&&Adjust<.999)AdjustmentIntermediateFrames++;if(oldScene!=null&&Slide<.999){if(Slide>0)SlideIntermediateFrames++;DrawScene(dc,oldScene,-direction*ActualWidth*Slide);DrawScene(dc,scene,direction*ActualWidth*(1-Slide));}else DrawScene(dc,scene,0);dc.Pop();RenderCount++;LastRenderedSettings=settings.Copy();LastRenderMilliseconds=watch.Elapsed.TotalMilliseconds;}
    }
    sealed class PreviewSession:IDisposable {
        public readonly string Path;public readonly System.Drawing.Bitmap Photo;public readonly BitmapSource Source;public readonly CameraData Metadata;Color[] palette;public Color[] Palette {get{if(palette==null)palette=EditorRenderer.Palette(Photo);return palette;}}
        string frostKey,stampPath;BitmapSource frost,stamp,cameraFrost;
        public PreviewSession(string path,CameraData camera=null){Path=path;Photo=Renderer.Load(path,1600);try{Source=Renderer.ToSource(Photo);Metadata=camera??CameraData.Read(path);}catch{Photo.Dispose();throw;}}
        public PreviewSession(string path,System.Drawing.Bitmap photo,CameraData camera){Path=path;Photo=(System.Drawing.Bitmap)photo.Clone();try{Source=Renderer.ToSource(Photo);Metadata=camera;}catch{Photo.Dispose();throw;}}
        public BitmapSource Frost(Settings s){
            if(s.Mode==CameraFrame.Mode){
                if(cameraFrost==null)cameraFrost=CameraFrame.Backdrop(Photo,s.SourceWidth>0?s.SourceHeight>s.SourceWidth:Photo.Height>Photo.Width);
                return cameraFrost;
            }
            if(s.Mode!=0||s.Background!=2)return null;var size=EditorRenderer.Layout(s.SourceWidth>0&&s.SourceHeight>0?new System.Drawing.Size(s.SourceWidth,s.SourceHeight):Photo.Size,s,1080).Canvas;string key=size.Width+":"+size.Height+":"+s.FrostBlur;if(key==frostKey)return frost;using(var b=Renderer.Frost(Photo,size,s.FrostBlur))frost=Renderer.ToSource(b);frostKey=key;return frost;}
        public BitmapSource Stamp(Settings s){if(s.Mode>=2||s.WatermarkMode!=2||string.IsNullOrEmpty(s.StampPath))return null;if(stampPath==s.StampPath)return stamp;if(!System.IO.File.Exists(s.StampPath))throw new System.IO.IOException("图片水印无法读取，请重新导入");using(var b=Renderer.Load(s.StampPath,2048))stamp=Renderer.ToSource(b);stampPath=s.StampPath;return stamp;}
        public void Dispose(){Photo.Dispose();frost=stamp=cameraFrost=null;}
    }
}
