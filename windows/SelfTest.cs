using System;
using System.IO;
using System.Linq;
using System.Drawing;
using System.Drawing.Imaging;
using System.Collections.Generic;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Media.Animation;
using System.Windows.Threading;
using System.Diagnostics;
using System.Reflection;
using System.Threading;
using System.Runtime.InteropServices;

namespace FilmFrame {
    public static class SelfTest {
        [DllImport("user32.dll")]static extern IntPtr SendMessage(IntPtr hwnd,int message,IntPtr wParam,IntPtr lParam);
        static int NativeHit(MainWindow window,System.Windows.Point point){return (int)SendMessage(new System.Windows.Interop.WindowInteropHelper(window).Handle,0x84,IntPtr.Zero,new IntPtr(((int)point.X&65535)|((int)point.Y<<16)));}
        static List<string> results=new List<string>();
        static List<string> performance=new List<string>();
        static string folder;
        static void Assert(bool value,string message){if(!value)throw new Exception(message);}
        static void Test(string name,Action body){body();results.Add("PASS  "+name);File.WriteAllLines(Path.Combine(folder,"test-results.txt"),results);}
        static void Await(Task task) {
            var frame=new DispatcherFrame();
            var timer=new DispatcherTimer {Interval=TimeSpan.FromMilliseconds(10)};timer.Tick+=delegate {if(task.IsCompleted){timer.Stop();frame.Continue=false;}};timer.Start();Dispatcher.PushFrame(frame);task.GetAwaiter().GetResult();
        }
        public static void Pump(){var frame=new DispatcherFrame();Dispatcher.CurrentDispatcher.BeginInvoke(DispatcherPriority.Background,new Action(delegate{frame.Continue=false;}));Dispatcher.PushFrame(frame);}
        public static void Capture(MainWindow window,string name) {
            Await(Task.Delay(180));window.UpdateLayout();Pump();
            var image=new RenderTargetBitmap((int)Math.Ceiling(window.Root.ActualWidth),(int)Math.Ceiling(window.Root.ActualHeight),96,96,PixelFormats.Pbgra32);image.Render(window.Root);
            var encoder=new PngBitmapEncoder();encoder.Frames.Add(BitmapFrame.Create(image));using(var output=File.Create(Path.Combine(folder,name+".png")))encoder.Save(output);
        }
        static void Click(Button button){button.RaiseEvent(new RoutedEventArgs(Button.ClickEvent));Pump();}
        static byte[] PreviewPixels(MainWindow window,string name) {
            window.UpdateLayout();Pump();var view=window.PreviewImage;
            var bitmap=new RenderTargetBitmap((int)Math.Ceiling(view.ActualWidth),(int)Math.Ceiling(view.ActualHeight),96,96,PixelFormats.Pbgra32);bitmap.Render(view);
            byte[] pixels=new byte[bitmap.PixelWidth*bitmap.PixelHeight*4];bitmap.CopyPixels(pixels,bitmap.PixelWidth*4,0);
            if(name!=null){var encoder=new PngBitmapEncoder();encoder.Frames.Add(BitmapFrame.Create(bitmap));using(var file=File.Create(Path.Combine(folder,name+".png")))encoder.Save(file);}
            return pixels;
        }
        static byte[] ReferenceBlur(byte[] bytes,int w,int h,int stride,int radius,bool horizontal) {
            byte[] output=new byte[bytes.Length];
            for(int y=0;y<h;y++)for(int x=0;x<w;x++) {
                int p=y*stride+x*4;for(int c=0;c<3;c++) {int sum=0;for(int k=-radius;k<=radius;k++){int xx=horizontal?Math.Max(0,Math.Min(w-1,x+k)):x,yy=horizontal?y:Math.Max(0,Math.Min(h-1,y+k));sum+=bytes[yy*stride+xx*4+c];}output[p+c]=(byte)(sum/(2*radius+1));}output[p+3]=255;
            }
            return output;
        }
        static void Fixture(string path,int w,int h) {
            using(var bitmap=new Bitmap(w,h))using(var g=Graphics.FromImage(bitmap)) {
                g.Clear(System.Drawing.Color.FromArgb(182,201,192));
                using(var sky=new System.Drawing.Drawing2D.LinearGradientBrush(new Rectangle(0,0,w,h),System.Drawing.Color.FromArgb(207,224,217),System.Drawing.Color.FromArgb(131,164,150),90))g.FillRectangle(sky,0,0,w,h);
                using(var sun=new SolidBrush(System.Drawing.Color.FromArgb(246,234,200)))g.FillEllipse(sun,w*.63f,h*.12f,w*.2f,w*.2f);
                using(var hill=new SolidBrush(System.Drawing.Color.FromArgb(73,112,87)))g.FillEllipse(hill,-w*.3f,h*.52f,w*1.4f,h);
                using(var hill=new SolidBrush(System.Drawing.Color.FromArgb(45,80,65)))g.FillEllipse(hill,w*.35f,h*.7f,w*1.4f,h);
                bitmap.Save(path,ImageFormat.Png);
            }
        }
        static Slider Slider(MainWindow w,string key){return Descendants(w.Root).OfType<Slider>().First(x=>Equals(x.Tag,key));}
        static IEnumerable<DependencyObject> Descendants(DependencyObject node){yield return node;for(int i=0;i<VisualTreeHelper.GetChildrenCount(node);i++)foreach(var item in Descendants(VisualTreeHelper.GetChild(node,i)))yield return item;}
        static void Set(MainWindow w,string key,double value){w.UpdateLayout();Pump();Slider(w,key).Value=value;Pump();}
        static void WaitRender(MainWindow w){Await(w.RenderCurrent());Await(Task.Delay(30));Pump();}
        static int Difference(Bitmap a,Bitmap b){int changed=0;for(int y=0;y<a.Height;y+=3)for(int x=0;x<a.Width;x+=3)if(a.GetPixel(x,y)!=b.GetPixel(x,y))changed++;return changed;}
        static string Watermark(string name,System.Drawing.Color color){string path=Path.Combine(folder,name+".png");using(var b=new Bitmap(140,60, System.Drawing.Imaging.PixelFormat.Format32bppArgb))using(var g=Graphics.FromImage(b)){g.Clear(color);b.Save(path,ImageFormat.Png);}return path;}
        sealed class ExifTag {public ushort Tag,Type;public uint Count;public byte[] Data;public ExifTag(int tag,int type,int count,byte[] data){Tag=(ushort)tag;Type=(ushort)type;Count=(uint)count;Data=data;}}
        static byte[] Ascii(string s){return System.Text.Encoding.ASCII.GetBytes(s+"\0");}
        static byte[] Rational(uint numerator,uint denominator){return BitConverter.GetBytes(numerator).Concat(BitConverter.GetBytes(denominator)).ToArray();}
        static void CameraFixture(string source,string path,string make,string model,int iso){
            byte[] tiff;using(var memory=new MemoryStream())using(var writer=new BinaryWriter(memory)){
                memory.SetLength(140);writer.Write(new byte[]{73,73,42,0,8,0,0,0});
                Action<int,ExifTag[]> writeIfd=delegate(int offset,ExifTag[] tags){memory.Position=offset;writer.Write((ushort)tags.Length);foreach(var tag in tags.OrderBy(t=>t.Tag)){writer.Write(tag.Tag);writer.Write(tag.Type);writer.Write(tag.Count);if(tag.Data.Length<=4){writer.Write(tag.Data);for(int i=tag.Data.Length;i<4;i++)writer.Write((byte)0);}else{long back=memory.Position+4;writer.Write((uint)memory.Length);memory.Position=memory.Length;writer.Write(tag.Data);memory.Position=back;}}writer.Write((uint)0);};
                string date="2026:10:29 12:34:56";
                writeIfd(8,new[]{new ExifTag(0x10f,2,make.Length+1,Ascii(make)),new ExifTag(0x110,2,model.Length+1,Ascii(model)),new ExifTag(0x112,3,1,BitConverter.GetBytes((ushort)1)),new ExifTag(0x132,2,20,Ascii(date)),new ExifTag(0x8769,4,1,BitConverter.GetBytes((uint)74))});
                writeIfd(74,new[]{new ExifTag(0x9003,2,20,Ascii(date)),new ExifTag(0x920a,5,1,Rational(50,1)),new ExifTag(0x829d,5,1,Rational(18,10)),new ExifTag(0x829a,5,1,Rational(1,250)),new ExifTag(0x8827,3,1,BitConverter.GetBytes((ushort)iso))});tiff=memory.ToArray();
            }
            using(var photo=Renderer.Load(source,1600)){var jpeg=Renderer.Jpeg(photo,95);using(var output=File.Create(path)){output.Write(jpeg,0,2);int length=tiff.Length+8;output.Write(new byte[]{255,225,(byte)(length>>8),(byte)length,69,120,105,102,0,0},0,10);output.Write(tiff,0,tiff.Length);output.Write(jpeg,2,jpeg.Length-2);}}
        }
        public static int Run(string output,Application app){
            folder=output;Directory.CreateDirectory(folder);MainWindow window=null;
            try{
                string landscape=Path.Combine(folder,"sample-landscape.png"),portrait=Path.Combine(folder,"sample-portrait.png");Fixture(landscape,1200,800);Fixture(portrait,800,1200);
                Test("default minimal white frame adds 2.0 per side without cropping",delegate{
                    using(var photo=Renderer.Load(landscape,1600)){var s=Settings.Defaults(0);var g=EditorRenderer.Layout(photo.Size,s,1080);Assert(g.Canvas.Width==1080&&g.Canvas.Height==729,"Wrong natural canvas");Assert(g.Frame.Width==1052&&g.Frame.Height==701,"Default frame geometry");using(var image=Renderer.Render(photo,s,1080)){Assert(image.GetPixel(0,0).R==255,"White frame missing");image.Save(Path.Combine(folder,"minimal-output.jpg"),ImageFormat.Jpeg);}}
                });
                Test("all eight visible ratios x three resolutions x portrait / landscape / panorama preserve full image",delegate{
                    Assert(string.Join(",",Renderer.Ratios)=="1:1,3:4,4:3,16:9,9:16,2:3,3:2,2.35:1","Ratio order");
                    foreach(int edge in new[]{1080,2160,4096})foreach(var photo in new[]{new System.Drawing.Size(1200,800),new System.Drawing.Size(800,1200),new System.Drawing.Size(1600,32)})for(int ratio=0;ratio<8;ratio++){
                        var s=Settings.Defaults(0);s.RatioLocked=true;s.Ratio=ratio;var g=EditorRenderer.Layout(photo,s,edge);Assert(g.Canvas==Renderer.Dimensions(ratio,edge),"Wrong ratio output");Assert(g.Frame.X>=0&&g.Frame.Y>=0&&g.Frame.X+g.Frame.Width<=g.Canvas.Width&&g.Frame.Y+g.Frame.Height<=g.Canvas.Height,"Cropping");Assert(Math.Abs(g.Frame.Width/(double)photo.Width-g.Frame.Height/(double)photo.Height)<.04,"Photo distorted");
                    }
                    Assert(Renderer.Dimensions(7,1080)==new System.Drawing.Size(1080,460),"2.35:1 rounding");
                });
                Test("independent margins, zero border, rounded photos and transparent pixels",delegate{
                    using(var photo=Renderer.Load(landscape,1600)){var s=Settings.Defaults(0);s.Margin=8;s.VerticalMargin=20;var a=EditorRenderer.Layout(photo.Size,s,1080);Assert(a.Frame.Y>a.Frame.X,"Separate margins ignored");s.Corner=30;using(var image=Renderer.Render(photo,s,1080)){Assert(image.GetPixel(a.Frame.X+1,a.Frame.Y+1).R==255,"Rounded corner missing");}}
                    using(var transparent=new Bitmap(100,100,System.Drawing.Imaging.PixelFormat.Format32bppArgb))using(var image=Renderer.Render(transparent,new Settings{Background=1,Margin=10,VerticalMargin=10},1080)){Assert(image.GetPixel(540,540).R==255&&image.GetPixel(0,0).R==0,"Alpha not flattened to white");}
                });
                Test("film square geometry, fine border on/off/zero, white/black and shadow directions",delegate{
                    using(var photo=Renderer.Load(landscape,1600)){var s=Settings.Defaults(1);Assert(s.Margin==3&&s.Border==.3&&s.BorderEnabled,"Film defaults");s.BorderEnabled=false;using(var a=Renderer.Render(photo,s,1080)){s.BorderEnabled=true;s.Border=0;using(var b=Renderer.Render(photo,s,1080))Assert(Difference(a,b)==0,"Zero differs from off");}
                        foreach(int color in new[]{0,1}){s.Border=1;s.BorderColor=color;var l=EditorRenderer.Layout(photo.Size,s,1080);using(var image=Renderer.Render(photo,s,1080))Assert(image.GetPixel(l.Frame.X-3,540).R==0,"Border color");}
                        s.Margin=12;s.Border=0;s.ShadowEnabled=true;s.ShadowSize=4;s.Corner=8;foreach(int angle in new[]{0,90,180,270}){s.Angle=angle;using(var image=Renderer.Render(photo,s,1080)){Assert(image.Width==1080&&image.Height==1080,"Film canvas");}System.Windows.Rect bounds;Assert(EditorRenderer.Shadow(EditorRenderer.Layout(photo.Size,s,1080),s,out bounds)!=null,"Shadow mask absent");}
                    }
                });
                Test("minimal shadow keeps the original canvas dimensions and preserves the full photo",delegate{
                    foreach(var source in new[]{new System.Drawing.Size(1200,800),new System.Drawing.Size(800,1200),new System.Drawing.Size(1600,32)})foreach(int edge in new[]{1080,2160,4096})for(int ratio=-1;ratio<8;ratio++){
                        var setting=Settings.Defaults(0);setting.Margin=setting.VerticalMargin=0;setting.ShadowSize=10;setting.RatioLocked=ratio>=0;setting.Ratio=Math.Max(0,ratio);var baseCanvas=EditorRenderer.Layout(source,setting,edge).Canvas;setting.ShadowEnabled=true;var layout=EditorRenderer.Layout(source,setting,edge);var frame=layout.Frame;double reserve=Math.Min(layout.Canvas.Width,layout.Canvas.Height)*.175;
                        Assert(frame.X>=reserve-2&&frame.Y>=reserve-2&&layout.Canvas.Width-frame.X-frame.Width>=reserve-2&&layout.Canvas.Height-frame.Y-frame.Height>=reserve-2,"Minimal shadow will clip");
                        Assert(Math.Abs(frame.Width/(double)source.Width-frame.Height/(double)source.Height)<.04,"Minimal shadow distorts photograph");
                        Assert(layout.Canvas==baseCanvas,"Shadow changed the output canvas dimensions");
                    }
                    using(var photo=Renderer.Load(landscape,1600)){var s=Settings.Defaults(0);using(var off=Renderer.Render(photo,s,1080)){s.ShadowEnabled=true;s.ShadowSize=0;using(var zero=Renderer.Render(photo,s,1080))Assert(Difference(off,zero)==0,"Zero shadow differs from disabled");}
                        foreach(int background in new[]{0,1,2}){s.Background=background;s.ShadowSize=4;s.Corner=8;foreach(int angle in new[]{0,90,180,270}){s.Angle=angle;var layout=EditorRenderer.Layout(photo.Size,s,1080);System.Windows.Rect bounds;Assert(EditorRenderer.Shadow(layout,s,out bounds)!=null&&bounds.Left>=-1&&bounds.Top>=-1&&bounds.Right<=layout.Canvas.Width+1&&bounds.Bottom<=layout.Canvas.Height+1,"Minimal rounded shadow mask clipped");using(var image=Renderer.Render(photo,s,1080)){if(background==0&&angle==90)image.Save(Path.Combine(folder,"minimal-shadow-output.jpg"),ImageFormat.Jpeg);}}}
                    }
                });
                Test("frost blur zero vs 100 changes background detail without whitening photo",delegate{
                    using(var photo=new Bitmap(400,400)){using(var g=Graphics.FromImage(photo))for(int x=0;x<400;x+=10)g.FillRectangle(x%20==0?System.Drawing.Brushes.DarkGreen:System.Drawing.Brushes.Gold,x,0,10,400);
                        using(var clear=Renderer.Frost(photo,new System.Drawing.Size(1080,1080),0))using(var blur=Renderer.Frost(photo,new System.Drawing.Size(1080,1080),100))Assert(Math.Abs(clear.GetPixel(180,200).R-clear.GetPixel(205,200).R)>Math.Abs(blur.GetPixel(90,100).R-blur.GetPixel(103,100).R),"Blur strength ineffective");
                        var s=Settings.Defaults(0);s.Background=2;s.Margin=s.VerticalMargin=25;s.FrostBlur=0;using(var a=Renderer.Render(photo,s,1080)){s.FrostBlur=100;using(var b=Renderer.Render(photo,s,1080))Assert(a.GetPixel(540,540)==b.GetPixel(540,540),"Blur changed original photo");}
                    }
                });
                Test("image watermark nine anchors, free XY, opacity and disabled legacy text",delegate{
                    using(var photo=Renderer.Load(landscape,1600)){var s=Settings.Defaults(0);s.WatermarkMode=2;s.StampPath=Watermark("anchors",System.Drawing.Color.Red);s.WatermarkSize=30;var stamp=Renderer.ToSource(photo);
                        var layout=EditorRenderer.Layout(photo.Size,s,1080);System.Windows.Media.FormattedText text;
                        for(int i=0;i<9;i++){s.WatermarkX=i%3*50;s.WatermarkY=i/3*50;var r=EditorRenderer.WatermarkBounds(layout,s,stamp,out text);Assert(!r.IsEmpty&&r.Left>=0&&r.Top>=0&&r.Right<=layout.Canvas.Width+.1&&r.Bottom<=layout.Canvas.Height+.1,"Watermark outside");}
                        s.WatermarkX=25;s.WatermarkY=72;var box=EditorRenderer.WatermarkBounds(layout,s,stamp,out text);Assert(Math.Abs(box.X-(layout.Canvas.Width-box.Width)*.25)<.001,"Free X ignored");using(var a=Renderer.Render(photo,s,1080)){s.WatermarkMode=1;Assert(EditorRenderer.WatermarkBounds(layout,s,stamp,out text).IsEmpty,"Legacy text visible");s.WatermarkMode=2;s.WatermarkOpacity=10;using(var b=Renderer.Render(photo,s,1080))Assert(Difference(a,b)>2,"Opacity ignored");}
                    }
                });
                Test("film watermark remains entirely in bottom margin",delegate{
                    using(var photo=Renderer.Load(portrait,1600)){var s=Settings.Defaults(1);s.WatermarkMode=2;var stamp=Renderer.ToSource(photo);var l=EditorRenderer.Layout(photo.Size,s,1080);FormattedText text;var box=EditorRenderer.WatermarkBounds(l,s,stamp,out text);Assert(box.Top>l.Frame.Y+l.Frame.Height+l.Frame.Border&&box.Bottom<=1080,"Watermark covers film photo");s.WatermarkMargin=100;var moved=EditorRenderer.WatermarkBounds(l,s,stamp,out text);Assert(moved.Y<box.Y,"Bottom margin control inactive");}
                });
                Test("color frame layout, deterministic five-color extraction and custom camera units",delegate{
                    using(var photo=Renderer.Load(landscape,1600)){var s=Settings.Defaults(2);s.CameraCustom=true;s.Make="Sony";s.Model="ILCE-7RM4A";s.Focal="50";s.Aperture="1.8";s.Exposure="1/250";s.Iso="400";
                        var data=new CameraData().Resolve(s);Assert(data.Camera=="Sony  ILCE-7RM4A"&&data.Parameters=="50mm   f/1.8   1/250s   ISO400","Camera units");var colors=EditorRenderer.Palette(photo);Assert(colors.Length==5&&colors.SequenceEqual(EditorRenderer.Palette(photo)),"Non deterministic palette");var layout=EditorRenderer.Layout(photo.Size,s,1080);Assert(layout.Frame.Y>0&&layout.Frame.Y+layout.Frame.Height<layout.Canvas.Height,"Editorial frame clipped");using(var a=Renderer.Render(photo,s,1080)){a.Save(Path.Combine(folder,"color-output.jpg"),ImageFormat.Jpeg);s.ColorCamera=false;s.ColorTitle="";using(var b=Renderer.Render(photo,s,1080))Assert(Difference(a,b)>20,"Color text missing");}
                    }
                });
                Test("color text compacts missing rows and film matches camera type and size",delegate{
                    using(var photo=Renderer.Load(landscape,1600)){
                        var setting=Settings.Defaults(2);setting.CameraCustom=true;setting.Make="Sony";setting.Model="ILCE-7RM4A";setting.Focal="50mm";setting.Aperture="f/1.8";setting.FilmName="Kodak Portra 400";var layout=EditorRenderer.Layout(photo.Size,setting,1080);
                        var full=EditorRenderer.ColorLines(layout,setting,new CameraData());Assert(full.Length==3&&full[0].Primary&&full[2].Primary&&full[0].Size==full[2].Size,"Film typography differs from camera");
                        using(var image=Renderer.Render(photo,setting,1080))image.Save(Path.Combine(folder,"color-full-lines.jpg"),ImageFormat.Jpeg);
                        setting.Make=setting.Model="";var missingCamera=EditorRenderer.ColorLines(layout,setting,new CameraData());Assert(missingCamera.Length==2&&missingCamera[0].Top==full[0].Top&&missingCamera[1].Top<full[2].Top,"Missing camera leaves a blank row");
                        using(var image=Renderer.Render(photo,setting,1080))image.Save(Path.Combine(folder,"color-no-camera.jpg"),ImageFormat.Jpeg);
                        setting.Focal=setting.Aperture="";var filmOnly=EditorRenderer.ColorLines(layout,setting,new CameraData());Assert(filmOnly.Length==1&&filmOnly[0].Top==full[0].Top,"Film-only row does not move up");
                        using(var withFilm=Renderer.Render(photo,setting,1080)){withFilm.Save(Path.Combine(folder,"color-film-only.jpg"),ImageFormat.Jpeg);setting.FilmName="";using(var blank=Renderer.Render(photo,setting,1080)){int minY=int.MaxValue,maxY=0,count=0;for(int y=0;y<withFilm.Height;y++)for(int x=0;x<withFilm.Width;x++)if(withFilm.GetPixel(x,y)!=blank.GetPixel(x,y)){minY=Math.Min(minY,y);maxY=Math.Max(maxY,y);count++;}Assert(count>20&&minY>=filmOnly[0].Top&&maxY<filmOnly[0].Top+layout.Unit*.07,"Film pixels do not occupy first available row");}}
                        Assert(EditorRenderer.ColorLines(layout,setting,new CameraData()).Length==0,"All blank fields leave a row");
                        setting.Make="Sony";setting.FilmName="Kodak Portra 400";var noParams=EditorRenderer.ColorLines(layout,setting,new CameraData());Assert(noParams.Length==2&&noParams[1].Value==setting.FilmName&&noParams[1].Top<full[2].Top&&noParams[0].Size==noParams[1].Size,"Missing parameters leave a gap");
                        setting.ColorCamera=false;Assert(EditorRenderer.ColorLines(layout,setting,new CameraData()).Length==0,"Camera switch does not hide compact lines");
                    }
                });
                Test("color title/date and all lower rows align visible ink to actual photo edges",delegate{
                    string metadata=Path.Combine(folder,"alignment-camera.jpg");CameraFixture(landscape,metadata,"Canon","EOS R5",400);
                    foreach(var sample in new[]{landscape,portrait})foreach(int edge in new[]{1080,2160})using(var photo=Renderer.Load(sample,2160)){
                        var setting=Settings.Defaults(2);setting.SourcePath=metadata;setting.CameraCustom=true;setting.Make="Canon";setting.Model="EOS R5";setting.Focal="50mm";setting.Aperture="f/1.8";setting.Exposure="1/250s";setting.Iso="ISO400";setting.FilmName="Kodak Gold 200";setting.ColorTitle=sample==landscape?"FilmFrame":"旅行记录";
                        var layout=EditorRenderer.Layout(photo.Size,setting,edge);var frame=layout.Frame;double u=layout.Unit;
                        using(var image=Renderer.Render(photo,setting,edge)){
                            Func<int,int,int,int,int[]> ink=delegate(int left,int top,int right,int bottom){int min=int.MaxValue,max=-1;for(int y=Math.Max(0,top);y<Math.Min(image.Height,bottom);y++)for(int x=Math.Max(0,left);x<Math.Min(image.Width,right);x++){var c=image.GetPixel(x,y);if(c.R<230||c.G<230||c.B<230){min=Math.Min(min,x);max=Math.Max(max,x);}}return new[]{min,max};};
                            var title=ink(0,0,image.Width,(int)(u*.15));Assert(Math.Abs(title[0]-frame.X)<=2,"Title ink not aligned to photo left");
                            var date=ink(0,(int)(u*.15),image.Width,frame.Y);Assert(Math.Abs(date[0]-frame.X)<=2,"Date ink not aligned to photo left");
                            foreach(var line in EditorRenderer.ColorLines(layout,setting,CameraData.Read(metadata))){int bottom=(int)Math.Ceiling(line.Top+EditorRenderer.Text(line.Value,line.Size,System.Windows.Media.Brushes.Black,false).Height);var box=ink((int)(frame.X+frame.Width*.44),(int)line.Top,frame.X+frame.Width+5,bottom);Assert(box[1]>=0&&Math.Abs(box[1]+1-(frame.X+frame.Width))<=2,"Lower text ink not aligned to photo right: "+line.Value);}
                            if(sample==landscape&&edge==2160)image.Save(Path.Combine(folder,"color-aligned-output.jpg"),ImageFormat.Jpeg);
                        }
                    }
                });
                Test("EXIF orientation 1-8 and strict bounded decode",delegate{
                    foreach(int orientation in Enumerable.Range(1,8)){string path=Path.Combine(folder,"exif-"+orientation+".jpg");using(var photo=Renderer.Load(landscape,1600)){byte[] jpeg=Renderer.Jpeg(photo,95);byte[] exif={0xFF,0xE1,0,34,69,120,105,102,0,0,73,73,42,0,8,0,0,0,1,0,0x12,1,3,0,1,0,0,0,(byte)orientation,0,0,0,0,0,0,0};using(var file=File.Create(path)){file.Write(jpeg,0,2);file.Write(exif,0,exif.Length);file.Write(jpeg,2,jpeg.Length-2);}}using(var b=Renderer.Load(path,600))Assert(Math.Max(b.Width,b.Height)==600&&(orientation>=5?b.Height>b.Width:b.Width>b.Height),"EXIF orientation wrong");}
                });
                Test("real EXIF camera, exposure, ISO and original date, automatic metadata stays per photo",delegate{
                    string a=Path.Combine(folder,"camera-sony.jpg"),b=Path.Combine(folder,"camera-canon.jpg");CameraFixture(landscape,a,"Sony","ILCE-7RM4A",400);CameraFixture(landscape,b,"Canon","EOS R5",800);var sony=CameraData.Read(a);var canon=CameraData.Read(b);
                    Assert(sony.Make=="Sony"&&sony.Model=="ILCE-7RM4A"&&sony.Parameters=="50mm   f/1.8   1/250s   ISO400"&&sony.Date=="2026.10.29 12:34","EXIF not read: "+sony.Camera+" / "+sony.Parameters+" / "+sony.Date);
                    Assert(CameraFrame.Detect(sony)==0&&CameraFrame.Detect(canon)==-1,"EXIF match and fallback");
                    Assert(CameraFrame.Detect(new CameraData{Make="NIKON CORPORATION",Model="NIKON Z 6_3"})==2&&CameraFrame.Detect(new CameraData{Make="Sony",Model="ILCE-7CM2"})==6,"Model aliases");
                    var settingsBody=Settings.Defaults(CameraFrame.Mode);
                    Assert(CameraFrame.Parameters(settingsBody,sony)=="f/1.8 · 1/250 s · ISO 400","Camera EXIF");
                    settingsBody.Exposure="1/90";
                    Assert(CameraFrame.Parameters(settingsBody,canon)=="f/1.8 · 1/90 s · ISO 800","Partial manual override");
                    Assert(CameraFrame.Parameters(settingsBody,null)=="1/90 s","Empty separators");
                    Assert(canon.Camera=="Canon  EOS R5"&&canon.Iso=="ISO800","Second photo metadata reused");var settings=Settings.Defaults(2);settings.SourcePath=a;using(var photo=Renderer.Load(a,1600))using(var one=Renderer.Render(photo,settings,1080)){settings.SourcePath=b;using(var two=Renderer.Render(photo,settings,1080))Assert(Difference(one,two)>3,"EXIF text reused across photos");}
                    Assert(new CameraData().Date==""&&CameraData.Read(landscape).Camera=="","Absent EXIF fabricated");
                });
                Test("high resolution irregular sources retain original aspect in preview and JPG dimensions",delegate{
                    string path=Path.Combine(folder,"irregular.png");Fixture(path,3217,1413);System.Drawing.Size original;using(var photo=Renderer.Load(path,1600,out original)){Assert(original.Width==3217&&original.Height==1413,"Original size lost");var settings=Settings.Defaults(0);settings.SourceWidth=original.Width;settings.SourceHeight=original.Height;var expected=EditorRenderer.Layout(original,settings,4096).Canvas;using(var rendered=Renderer.Render(photo,settings,4096))Assert(rendered.Width==expected.Width&&rendered.Height==expected.Height,"Downsampling changed canvas dimensions");}
                });
                Test("worker rendering, real 4096 JPG, quality and no clobber",delegate{
                    var s=Settings.Defaults(0);s.RatioLocked=true;s.Ratio=3;s.LongEdge=4096;string dest=Path.Combine(folder,"renderer-exports");string a=null,b=null;Await(Task.Run(delegate{a=Renderer.Export(landscape,s,dest,1,"fixed");b=Renderer.Export(landscape,s,dest,1,"fixed");}));Assert(a!=b&&File.Exists(a),"Existing export overwritten");using(var img=System.Drawing.Image.FromFile(a))Assert(img.Width==4096&&img.Height==2304&&img.RawFormat.Guid==ImageFormat.Jpeg.Guid,"Wrong high JPG");using(var photo=Renderer.Load(landscape,1600))using(var image=Renderer.Render(photo,s,1080))Assert(Renderer.Jpeg(image,15).Length<Renderer.Jpeg(image,100).Length,"Quality inactive");
                });
                window=new MainWindow(true);app.MainWindow=window;window.Show();Pump();
                Test("two-level home with four modes and preserved compact chrome",delegate{
                    Assert(window.HomeVisible&&!window.ContentArea.IsVisible,"Initial home absent");Assert(new[]{0,1,2,3}.All(i=>window.Buttons["home:"+i].IsVisible),"Mode entry absent");Assert(window.Width==1160&&window.Height==740,"Compact size changed");foreach(int index in new[]{0,1,2,3}){
                        var card=window.Buttons["home:"+index];
                        var row=(System.Windows.Controls.DockPanel)card.Content;
                        var icon=(System.Windows.Controls.Image)row.Children[0];
                        Assert(icon.Source!=null && Math.Abs(icon.ActualWidth-card.ActualWidth/4)<1 && icon.ActualWidth==icon.ActualHeight,"Home icon geometry");
                        Assert(((System.Windows.Controls.TextBlock)row.Children[2]).TextAlignment==System.Windows.TextAlignment.Center,"Home title alignment");
                    }
                    Capture(window,"FilmFrame-Windows-home");
                });
                Test("Mac rounded icon retains Android artwork and is assigned to the native window",delegate{
                    Assert(window.Icon!=null&&window.Icon.Width>0,"Native window icon missing");Assert(((BitmapSource)window.Icon).PixelWidth==256,"Title icon did not select the highest-resolution frame");var headerIcon=Descendants(window.Root).OfType<System.Windows.Controls.Image>().First(image=>image.Width==20&&image.Height==20);Assert(ReferenceEquals(headerIcon.Source,window.Icon)&&RenderOptions.GetBitmapScalingMode(headerIcon)==BitmapScalingMode.HighQuality,"Title icon does not use the HD source and high quality scaling");using(var icon=System.Drawing.Icon.ExtractAssociatedIcon(Assembly.GetExecutingAssembly().Location))using(var bitmap=icon.ToBitmap()){Assert(bitmap.GetPixel(0,0).A<10,"Icon corners are not transparent");var green=bitmap.GetPixel(bitmap.Width/2,1);Assert(green.R==36&&green.G==105&&green.B==80,"EXE icon background differs from Android");var paper=bitmap.GetPixel(bitmap.Width/2,(int)(bitmap.Height*.20));Assert(paper.R>245&&paper.G>245&&paper.B>245,"Android white print frame missing");var center=bitmap.GetPixel(bitmap.Width/2,bitmap.Height/2);Assert(center.R!=paper.R,"Photo artwork missing");}
                });
                Test("Windows button order, native hit targets, resize/minimize/maximize/restore",delegate{
                    double last=-1;foreach(var key in new[]{"window:minimize","window:maximize","window:close"}){var dot=window.Buttons[key];var p=dot.TransformToAncestor(window.Root).Transform(new System.Windows.Point(dot.ActualWidth/2,dot.ActualHeight/2));Assert(p.X>last&&p.X>window.Root.ActualWidth-120,"Wrong Windows order");last=p.X;Assert(NativeHit(window,dot.PointToScreen(new System.Windows.Point(dot.ActualWidth/2,dot.ActualHeight/2)))==1,"Button hit intercepted");}
                    Assert(NativeHit(window,window.Root.PointToScreen(new System.Windows.Point(window.Root.ActualWidth/2,19)))==2,"Native drag missing");Click(window.Buttons["window:minimize"]);Assert(window.WindowState==WindowState.Minimized,"Minimize");window.WindowState=WindowState.Normal;window.Activate();Click(window.Buttons["window:maximize"]);Await(Task.Delay(80));Assert(window.WindowState==WindowState.Maximized&&window.Root.ActualHeight<=SystemParameters.WorkArea.Height+20,"Max workarea");Capture(window,"FilmFrame-Windows-maximized");Click(window.Buttons["window:maximize"]);Assert(window.WindowState==WindowState.Normal,"Restore");
                });
                Test("mode entry, empty dash, batch import, duplicate and invalid images",delegate{
                    Click(window.Buttons["home:0"]);Assert(!window.HomeVisible&&window.Values.Margin==2&&window.Values.EqualBorders,"Default minimal entry");Assert(window.Summary.Text=="—"&&!window.ExportButton.IsEnabled,"Empty state");Capture(window,"FilmFrame-Windows-empty");string invalid=Path.Combine(folder,"invalid.jpg");File.WriteAllText(invalid,"invalid");Await(window.AddPaths(new[]{landscape,portrait,landscape,invalid}));window.HideModal();WaitRender(window);Assert(window.Photos.Count==2&&window.Selected==0&&window.PreviewImage.Source!=null,"Import failed");Capture(window,"FilmFrame-Windows-collapsed");
                    Assert(!window.ContentArea.IsVisible,"Frame settings opened automatically");
                    Click(window.Buttons["section:frame"]);
                    Assert(window.ContentArea.IsVisible,"Frame menu did not open");
                    Capture(window,"FilmFrame-Windows-main");
                });
                Test("minimal shadow controls match film, render live and retain per-photo / synced state",delegate{
                    Assert(window.ShadowSwitch!=null&&!window.Values.ShadowEnabled&&window.ShadowDetails.Visibility==Visibility.Collapsed,"Minimal shadow default incorrect");window.ShadowSwitch.IsChecked=true;Set(window,"shadow",72);Set(window,"angle",135);WaitRender(window);Await(Task.Delay(180));Assert(window.Values.ShadowSize==7.2&&window.Values.Angle==135,"Shadow sliders do not edit state");Click(window.Buttons["shadow:plus"]);Click(window.Buttons["angle:minus"]);Assert(Math.Abs(window.Values.ShadowSize-7.3)<.001&&window.Values.Angle==134,"Shadow increments differ from film");WaitRender(window);Capture(window,"FilmFrame-Windows-minimal-shadow");
                    window.SelectPhoto(1);Assert(!window.Values.ShadowEnabled,"Minimal shadow leaked between photos");window.SelectPhoto(0);Assert(window.Values.ShadowEnabled&&window.Values.Angle==134,"Minimal shadow edit lost");window.SyncPhotos();window.SelectPhoto(1);Assert(window.Values.ShadowEnabled&&window.Values.ShadowSize==7.3,"Minimal shadow not synced");Set(window,"angle",20);window.SelectPhoto(0);Assert(window.Values.Angle==134,"Synced shadow changes remain aliased");
                    var settings=window.Values.Copy();settings.LongEdge=1080;string result=null;Await(Task.Run(delegate{result=Renderer.Export(landscape,settings,Path.Combine(folder,"minimal-shadow-export"),1,"shadow");}));using(var actual=System.Drawing.Image.FromFile(result))Assert(Math.Max(actual.Width,actual.Height)==1080,"Minimal shadow JPG failed");
                    window.ShadowSwitch.IsChecked=false;window.SelectPhoto(1);window.ShadowSwitch.IsChecked=false;window.SelectPhoto(0);WaitRender(window);Await(Task.Delay(180));Assert(!window.Values.ShadowEnabled&&window.PreviewImage.LastRenderedSettings.Mode==0,"Minimal shadow did not turn off");
                });
                Test("preloaded navigation is immediate, retains a source and performs no repeated decode",delegate{
                    WaitRender(window);Await(window.PreloadNeighbors());Await(Task.Delay(250));Await(window.PreloadNeighbors());int decodes=window.PreviewDecodeCount,hits=window.PreviewCacheHits;var times=new List<double>();
                    for(int i=0;i<12;i++){int index=(i+1)%2;var watch=Stopwatch.StartNew();window.SelectPhoto(index);times.Add(watch.Elapsed.TotalMilliseconds);Assert(window.PreviewImage.Source!=null&&window.PreviewImage.PhotoPath==window.Photos[index].Path,"Warm photo switch blanked or awaited disk");Pump();}
                    Assert(window.PreviewDecodeCount==decodes&&window.PreviewCacheHits>=hits+10,"Warm navigation decoded again");Assert(window.PreviewCachedPhotos<=3,"Photo cache is unbounded");times.Sort();performance.Add("12 preloaded photo selections: median="+times[6].ToString("0.00")+" ms; max="+times.Last().ToString("0.00")+" ms; additional image decodes=0.");
                    Await(Task.Delay(250));PreviewPixels(window,"FilmFrame-Windows-switch-000");var samePane=window.SettingsScroll;int slides=window.PreviewImage.SlideCount,slideFrames=window.PreviewImage.SlideIntermediateFrames;window.SelectPhoto(1);Assert(window.SettingsScroll==samePane,"Photo navigation rebuilt the editor");Assert(window.PreviewImage.SlideCount>slides,"Slide transition did not start");window.PreviewImage.BeginAnimation(LivePreview.SlideProperty,null);window.PreviewImage.Slide=.65;PreviewPixels(window,"FilmFrame-Windows-switch-070");Assert(window.PreviewImage.Slide>0&&window.PreviewImage.Slide<1&&window.PreviewImage.SlideIntermediateFrames>slideFrames,"Slide has no actual intermediate drawing");window.PreviewImage.Slide=1;PreviewPixels(window,"FilmFrame-Windows-switch-270");Assert(window.PreviewImage.Slide>=.999&&window.PreviewImage.PhotoPath==portrait,"Slide did not settle on target");window.SelectPhoto(0);WaitRender(window);Await(Task.Delay(240));

                });
                Test("frame geometry animates during adjustment and settles without photo I/O or JPEG work",delegate{
                    WaitRender(window);Await(Task.Delay(180));int decoded=window.PreviewDecodeCount,estimates=window.EstimateCount;long animations=window.PreviewImage.AdjustmentCount;int intermediate=window.PreviewImage.AdjustmentIntermediateFrames;byte[] first=PreviewPixels(window,"FilmFrame-Windows-adjust-000");Slider(window,"margin").Value=190;Assert(window.PreviewImage.AdjustmentCount>animations,"Frame transition absent");window.PreviewImage.BeginAnimation(LivePreview.AdjustProperty,null);window.PreviewImage.Adjust=.65;byte[] middle=PreviewPixels(window,"FilmFrame-Windows-adjust-045");Assert(window.PreviewImage.Adjust>0&&window.PreviewImage.Adjust<1,"Frame transition has no intermediate state");window.PreviewImage.Adjust=1;byte[] final=PreviewPixels(window,"FilmFrame-Windows-adjust-215");Assert(!first.SequenceEqual(middle)&&!middle.SequenceEqual(final)&&window.PreviewImage.AdjustmentIntermediateFrames>intermediate&&window.PreviewImage.Adjust>=.999,"Frame geometry did not move and settle");Assert(window.PreviewDecodeCount==decoded&&window.EstimateCount==estimates,"Animation decoded or encoded photos");Set(window,"margin",20);WaitRender(window);Await(Task.Delay(160));

                });
                Test("0.1 controls, equal borders and manual edit returns to free ratio",delegate{
                    Click(window.Buttons["margin:plus"]);Assert(Math.Abs(window.Values.Margin-2.1)<.001&&window.Values.VerticalMargin==window.Values.Margin,"Fine step / equal sides");Click(window.Buttons["section:canvas"]);Click(window.Buttons["ratioPicker"]);Pump();Click(window.Buttons["ratio:7"]);WaitRender(window);Assert(window.Values.RatioLocked&&!window.Values.EqualBorders,"Ratio choice");Capture(window,"FilmFrame-Windows-canvas");Click(window.Buttons["section:frame"]);Click(window.Buttons["margin:plus"]);Assert(!window.Values.RatioLocked,"Manual ratio lock retained");
                });
                Test("per-photo settings survive thumbnail changes and fresh import uses defaults",delegate{
                    window.Values.Margin=13;window.Values.VerticalMargin=7;window.Values.Quality=44;window.Changed();window.SelectPhoto(1);Assert(window.Values.Margin==2&&window.Values.Quality==90,"New photo inherited edits");window.Values.Margin=4;window.Values.Corner=9;window.Changed();window.SelectPhoto(0);Assert(window.Values.Margin==13&&window.Values.VerticalMargin==7&&window.Values.Quality==44,"Current edits lost");
                });
                Test("fixed sync button across thumbnail scroll; copy then edit remains independent",delegate{
                    var sync=window.Buttons["sync:all"];var before=sync.PointToScreen(new System.Windows.Point());window.ThumbnailScroll.ScrollToRightEnd();Pump();var after=sync.PointToScreen(new System.Windows.Point());Assert(before==after&&sync.IsEnabled,"Sync scrolls with queue");Click(sync);window.SelectPhoto(1);Assert(window.Values.Margin==13&&window.Values.Quality==44,"Sync missed edit fields");window.Values.Margin=18;window.Changed();window.SelectPhoto(0);Assert(window.Values.Margin==13,"Post-sync mutation leaked");
                });
                Test("black canvas, frost control, latest preview resource and no stale photo",delegate{
                    Click(window.Buttons["section:canvas"]);Click(window.Buttons["ratio:0"]);Click(window.Buttons["canvas:1"]);WaitRender(window);Capture(window,"FilmFrame-Windows-black");Click(window.Buttons["canvas:2"]);Set(window,"frost",0);WaitRender(window);Capture(window,"FilmFrame-Windows-frost-clear");Set(window,"frost",90);window.SelectPhoto(1);window.SelectPhoto(0);WaitRender(window);Assert(window.PreviewImage.PhotoPath==landscape&&window.PreviewImage.ResourceKey==window.PreviewResourceKey(landscape,window.Values),"Stale resource applied");Capture(window,"FilmFrame-Windows-frosted");
                });
                Test("PNG watermark immutable import, batch sync, replacement cannot alter another photo",delegate{
                    Click(window.Buttons["section:watermark"]);string red=Watermark("red",System.Drawing.Color.Red),blue=Watermark("blue",System.Drawing.Color.Blue);Await(window.ImportWatermark(red));window.Values.WatermarkX=50;window.Values.WatermarkY=50;window.Values.WatermarkOpacity=100;window.Changed();string original=window.Values.StampPath;window.SyncPhotos();window.SelectPhoto(1);Await(window.ImportWatermark(blue));Assert(window.Values.StampPath!=original&&File.Exists(original),"Stamp overwritten");window.SelectPhoto(0);Assert(window.Values.StampPath==original,"Synced reference changed");WaitRender(window);Capture(window,"FilmFrame-Windows-image-watermark");
                });
                Test("watermark presets persist, replace same name and retain independent image",delegate{
                    window.SavePreset("签名",0);var store=new PresetStore(Program.DataFolder);Assert(store.Items.Count==1&&store.Items[0].Values.StampPath!=window.Values.StampPath&&File.Exists(store.Items[0].Values.StampPath),"Preset image not copied");string presetImage=store.Items[0].Values.StampPath;Await(window.ImportWatermark(Watermark("green",System.Drawing.Color.Green)));window.ApplyPreset(store.Items[0]);Assert(window.Values.StampPath==presetImage,"Preset did not restore");window.SavePreset("签名",0);store=new PresetStore(Program.DataFolder);Assert(store.Items.Count==1,"Same name duplicated");
                });
                Test("real batch shares resolution and quality but preserves each photo's watermark",delegate{
                    window.Values.LongEdge=1080;window.Values.Quality=72;window.Values.WatermarkX=50;window.Values.WatermarkY=50;window.Values.WatermarkOpacity=100;window.Changed();window.SelectPhoto(1);window.Values.LongEdge=2160;window.Values.Quality=94;window.Values.WatermarkX=50;window.Values.WatermarkY=50;window.Values.WatermarkOpacity=100;window.Changed();window.BatchLongEdge=2160;window.BatchQuality=79;string target=Path.Combine(folder,"mixed-export");Await(window.ExportAll(target));var files=Directory.GetFiles(target,"*.jpg").OrderBy(x=>x).ToArray();Assert(files.Length==2,"Batch incomplete");for(int i=0;i<2;i++)using(var b=new Bitmap(files[i])){Assert(Math.Max(b.Width,b.Height)==2160,"Batch long edge not shared");var c=b.GetPixel(b.Width/2,b.Height/2);Assert(i==0?c.R>220&&c.B<30:c.B>220&&c.R<30,"Batch stamp not independent");}for(int i=0;i<files.Length;i++){
                        var state=window.StateFor(window.Photos[i]).Copy();state.LongEdge=2160;state.Quality=79;state.SourcePath=window.Photos[i].Path;
                        using(var source=Renderer.Load(state.SourcePath,2160))
                        using(var rendered=Renderer.Render(source,state,2160))
                            Assert(File.ReadAllBytes(files[i]).SequenceEqual(Renderer.Jpeg(rendered,79)),"Batch quality was not used");
                    }
                    Capture(window,"FilmFrame-Windows-success");window.HideModal();
                });
                Test("destination is selected on every export; cancel writes nothing",delegate{
                    int requests=0;string original=window.OutputFolder;int before=Directory.GetFiles(original,"*.jpg").Length;window.SelectDestination=delegate{requests++;return null;};Await(window.ExportAll());Assert(requests==1&&!window.Busy&&Directory.GetFiles(original,"*.jpg").Length==before,"Cancel wrote files");string selected=Path.Combine(folder,"chosen");window.SelectDestination=delegate{requests++;return selected;};Await(window.ExportAll());window.HideModal();Assert(requests==2&&Directory.GetFiles(selected,"*.jpg").Length==2&&window.OutputFolder==selected,"Selected path not used");
                });
                Test("export settings persist across selection and share one dialog with progress and results",delegate{
                    window.SelectPhoto(0);
                    window.ShowExportSettings();
                    Click(window.Buttons["clarity:0"]);
                    window.QualitySlider.Value=63;
                    WaitRender(window);
                    using(var photo=Renderer.Load(landscape,2160))
                    using(var image=Renderer.Render(photo,window.Values,1080))
                        Assert(window.Summary.Text.EndsWith(Renderer.SizeText(Renderer.Jpeg(image,63).Length)),"Incorrect current-photo size estimate");
                    Capture(window,"FilmFrame-Windows-export");
                    Click(window.Buttons["modal:cancel"]);
                    window.SelectPhoto(1);
                    window.ShowExportSettings();
                    Assert(window.QualitySlider.Value==63&&window.BatchLongEdge==1080,"Batch settings changed with photo selection");
                    var shell=window.ModalLayer.Children[0];
                    window.SelectDestination=delegate{return null;};
                    Click(window.Buttons["export:confirm"]);
                    Assert(!window.Busy&&ReferenceEquals(shell,window.ModalLayer.Children[0]),"Folder cancellation dismissed settings");
                    var target=Path.Combine(folder,"shared-dialog");
                    window.SelectDestination=delegate{return target;};
                    var gate=(SemaphoreSlim)typeof(MainWindow).GetField("renderGate",BindingFlags.NonPublic|BindingFlags.Instance).GetValue(window);
                    gate.Wait();
                    try{
                        Click(window.Buttons["export:confirm"]);
                        Assert(window.Busy&&ReferenceEquals(shell,window.ModalLayer.Children[0]),"Progress replaced the dialog shell");
                        Capture(window,"FilmFrame-Windows-export-progress");
                    }finally{gate.Release();}
                    var deadline=Stopwatch.StartNew();
                    while(window.Busy&&deadline.ElapsedMilliseconds<10000)Await(Task.Delay(25));
                    Assert(!window.Busy&&ReferenceEquals(shell,window.ModalLayer.Children[0])&&Directory.GetFiles(target,"*.jpg").Length==2,"Result did not appear in original dialog");
                    window.HideModal();
                });
                Test("home re-entry resets batch mode, presets stay; film frame and image watermark",delegate{
                    window.ShowHome();Assert(window.HomeVisible,"Back failed");window.EnterEditor(0);Assert(window.Values.Margin==2&&window.Values.WatermarkMode==0&&new PresetStore(Program.DataFolder).Items.Count==1,"Re-entry did not reset");window.ShowHome();window.EnterEditor(1);Click(window.Buttons["section:frame"]);Assert(window.Values.Mode==1&&window.Values.BorderEnabled,"Film defaults");window.ShadowSwitch.IsChecked=true;Set(window,"shadow",40);Set(window,"corner",70);WaitRender(window);for(int i=1;i<=3;i++){
                        Click(window.Buttons["filmRatio:"+(i%3)]);WaitRender(window);
                        using(var src=Renderer.Load(portrait,1600))using(var filmOutput=Renderer.Render(src,window.Values,1080)){
                            Assert(filmOutput.Width==(i==1?810:i==2?608:1080)&&filmOutput.Height==1080,"Film ratio export");
                        }
                        if(i==1)Capture(window,"FilmFrame-Windows-film");
                    }Click(window.Buttons["section:watermark"]);Assert(!window.Buttons.ContainsKey("watermark:mode:1")&&!window.Buttons.ContainsKey("watermark:color:0"),"Text controls present");Click(window.Buttons["watermark:mode:2"]);Await(window.ImportWatermark(Watermark("film-image",System.Drawing.Color.Red)));WaitRender(window);Capture(window,"FilmFrame-Windows-watermark");window.SettingsScroll.ScrollToBottom();Pump();Capture(window,"FilmFrame-Windows-watermark-position");
                });
                Test("color metadata fields, EXIF mode and per-photo custom state",delegate{
                    window.ShowHome();window.EnterEditor(2);Assert(!window.ContentArea.IsVisible,"Color settings opened automatically");
                    Click(window.Buttons["section:color"]);Assert(window.ContentArea.IsVisible,"Color frame menu did not open");
                    Click(window.Buttons["section:color"]);Assert(!window.ContentArea.IsVisible,"Color frame menu did not close");
                    Capture(window,"FilmFrame-Windows-color-collapsed");Click(window.Buttons["section:color"]);Click(window.Buttons["camera:mode:1"]);var inputs=Descendants(window.Root).OfType<TextBox>().ToDictionary(x=>(string)x.Tag);Assert(inputs.Where(x=>x.Key.StartsWith("camera:")).All(x=>x.Value.Text==""&&Convert.ToString(x.Value.ToolTip)==""),"Custom fields retain sample hints");Capture(window,"FilmFrame-Windows-camera-empty");inputs["camera:make"].Text="Sony";inputs["camera:model"].Text="ILCE-7RM4A";inputs["camera:focal"].Text="70mm";inputs["camera:aperture"].Text="f/4.0";inputs["camera:exposure"].Text="1/1250s";inputs["camera:iso"].Text="ISO100";WaitRender(window);Capture(window,"FilmFrame-Windows-color");window.SettingsScroll.ScrollToBottom();Pump();Capture(window,"FilmFrame-Windows-camera");window.Values.ColorTitle="Photo B";window.Values.ColorDate=false;window.Values.ColorCamera=false;
                    var colorPane=window.SettingsScroll;window.SyncPhotos();window.SelectPhoto(0);
                    Assert(window.SettingsScroll==colorPane&&inputs["camera:make"].Text==""&&inputs["color:title"].Text=="Photo B","Color fields were stale or rebuilt");
                    Assert(!window.Values.CameraCustom&&window.Values.Make==""&&window.Values.ColorTitle=="Photo B","Color sync replaced photo content");
                    Assert(!window.Values.ColorDate&&!window.Values.ColorCamera,"Display flags missing");
                    window.Values.ColorTitle="";window.SyncPhotos();
                    Assert(window.StateFor(window.Photos[1]).ColorTitle=="","Blank title should clear the batch");
                    window.Values.CameraCustom=true;window.Values.Model="EOS R5";window.Values.Iso="800";window.Values.FilmName="Ektar 100";window.Values.Make="Canon";window.Changed();window.SelectPhoto(1);Assert(window.Values.Make=="Sony"&&inputs["camera:make"].Text=="Sony","Custom fields aliased");window.Values.ColorDate=true;window.Values.ColorCamera=true;window.Changed();Click(window.Buttons["camera:mode:0"]);Assert(!window.Values.CameraCustom,"EXIF choice missing");window.SavePreset("色卡",2);Assert(new PresetStore(Program.DataFolder).Items.Any(x=>x.Kind==2),"Color preset missing");
                });
                Test("film chooser contains exactly six requested stocks in three specified rows",delegate{
                    Assert(MainWindow.CommonFilms.SequenceEqual(new[]{"Kodak Gold 200","Kodak ColorPlus 200","Kodak UltraMax 400","Kodak Ektar 100","Fujifilm 200","Fujifilm 400"}),"Wrong film options or row order");window.ShowFilmPicker();var choices=window.Buttons.Where(x=>x.Key.StartsWith("film:choice:")).OrderBy(x=>x.Key).Select(x=>x.Value).ToArray();Assert(choices.Length==6,"Extra film choices visible");Capture(window,"FilmFrame-Windows-film-six");Click(window.Buttons["modal:cancel"]);
                });
                Test("film picker common/custom/cancel, separate export line, per-photo sync and presets",delegate{
                    Click(window.Buttons["camera:mode:1"]);window.SettingsScroll.ScrollToBottom();Pump();Click(window.Buttons["camera:film"]);Capture(window,"FilmFrame-Windows-film-picker");Click(window.Buttons["film:choice:0"]);Click(window.Buttons["film:confirm"]);Assert(window.Values.FilmName=="Kodak Gold 200","Common film choice lost");WaitRender(window);window.SettingsScroll.ScrollToBottom();Capture(window,"FilmFrame-Windows-color-film");
                    using(var photo=Renderer.Load(window.Photos[window.Selected].Path,2160)){var setting=window.Values.Copy();using(var one=Renderer.Render(photo,setting,1080)){setting.FilmName="";using(var two=Renderer.Render(photo,setting,1080)){var layout=EditorRenderer.Layout(new System.Drawing.Size(setting.SourceWidth,setting.SourceHeight),setting,1080);int line=(int)(layout.Frame.Y+layout.Frame.Height+layout.Unit*.17);int changed=0;for(int y=0;y<one.Height;y+=2)for(int x=0;x<one.Width;x+=2)if(one.GetPixel(x,y)!=two.GetPixel(x,y)){Assert(y>=line,"Film replaced camera line or photo");changed++;}Assert(changed>5,"Film line not rendered");}}}
                    window.ShowFilmPicker();var input=Descendants(window.ModalLayer).OfType<TextBox>().First();Assert(input.MaxLength==48,"Film input limit");input.Text="自定义胶卷 250D";Click(window.Buttons["film:confirm"]);Assert(window.Values.FilmName=="自定义胶卷 250D","Manual film input lost");window.ShowFilmPicker();Click(window.Buttons["film:choice:3"]);Click(window.Buttons["modal:cancel"]);Assert(window.Values.FilmName=="自定义胶卷 250D","Cancel modified film");
                    window.SyncPhotos();window.SelectPhoto(0);Assert(window.Values.FilmName=="Ektar 100"&&window.Values.Model=="EOS R5"&&window.Values.Iso=="800"&&window.Values.Make=="Canon"&&window.Values.ColorDate&&window.Values.ColorCamera,"Per-photo data or style lost");window.Values.FilmName="Kodak Gold 200";window.Changed();window.SelectPhoto(1);Assert(window.Values.FilmName=="自定义胶卷 250D","Film edits shared mutable state");window.SavePreset("色卡",2);var preset=new PresetStore(Program.DataFolder).Items.First(x=>x.Kind==2);var restored=Settings.Defaults(2);PresetStore.Apply(restored,preset);Assert(restored.FilmName=="自定义胶卷 250D","Film preset not persisted");
                    string exported=null;var state=window.Values.Copy();string source=window.Photos[window.Selected].Path;Await(Task.Run(delegate{exported=Renderer.Export(source,state,Path.Combine(folder,"film-export"),1,"film");}));File.Copy(exported,Path.Combine(folder,"color-film-output.jpg"));
                    var saved=window.Values.Copy();window.Values.Make=window.Values.Model="";window.Changed();window.BuildSettingsPage("color");WaitRender(window);window.SettingsScroll.ScrollToBottom();Capture(window,"FilmFrame-Windows-compact-no-camera");
                    window.Values.Focal=window.Values.Aperture=window.Values.Exposure=window.Values.Iso="";window.Changed();window.BuildSettingsPage("color");WaitRender(window);window.SettingsScroll.ScrollToBottom();Capture(window,"FilmFrame-Windows-compact-film-only");window.Values=saved;window.BuildSettingsPage("color");window.Changed();

                });
                Test("compact 960x620 layout, all settings reachable inside their own card",delegate{
                    window.Width=960;window.Height=620;Pump();var end=window.ContentArea.TransformToAncestor(window.Root).Transform(new System.Windows.Point(window.ContentArea.ActualWidth,window.ContentArea.ActualHeight));Assert(end.X<=window.Root.ActualWidth+1&&end.Y<=window.Root.ActualHeight+1,"Editor overflow");Capture(window,"FilmFrame-Windows-small");window.Width=1160;window.Height=740;Pump();
                });
                Test("overflowing photo strip keeps sync fixed, late imports start fresh, preset delete dialog",delegate{
                    var extra=new MainWindow(true);extra.Show();extra.EnterEditor(0);Click(extra.Buttons["section:frame"]);var paths=new List<string>();for(int i=0;i<10;i++){string path=Path.Combine(folder,"batch-"+i+".png");File.Copy(landscape,path);paths.Add(path);}
                    Await(extra.AddPaths(paths.Take(2).ToArray()));extra.Values.Margin=19;extra.Values.VerticalMargin=19;extra.Changed();Await(extra.AddPaths(paths.Skip(2).ToArray()));WaitRender(extra);extra.SelectPhoto(9);Assert(extra.PreviewImage.Source!=null,"Cold selection clears visible photo");Assert(extra.Values.Margin==2&&extra.Values.Quality==90,"Late import inherited edits");WaitRender(extra);extra.UpdateLayout();Pump();var button=extra.Buttons["sync:all"];var before=button.PointToScreen(new System.Windows.Point());extra.ThumbnailScroll.ScrollToRightEnd();Pump();Assert(extra.ThumbnailScroll.HorizontalOffset>100&&button.PointToScreen(new System.Windows.Point())==before,"Sync moved or strip did not scroll");Capture(extra,"FilmFrame-Windows-batch-sync");
                    Click(extra.Buttons["section:watermark"]);Await(extra.ImportWatermark(Watermark("preset-temp",System.Drawing.Color.Blue)));Click(extra.Buttons["preset:save"]);var name=Descendants(extra.ModalLayer).OfType<TextBox>().First();name.Text="临时预设";Click(extra.Buttons["preset:confirm"]);Assert(new PresetStore(Program.DataFolder).Items.Any(x=>x.Name=="临时预设"),"Preset dialog did not save");var target=extra.Buttons["preset:apply:临时预设"];target.RaiseEvent(new System.Windows.Input.MouseButtonEventArgs(System.Windows.Input.Mouse.PrimaryDevice,0,System.Windows.Input.MouseButton.Right){RoutedEvent=UIElement.PreviewMouseRightButtonUpEvent});Pump();Assert(extra.ModalLayer.IsVisible,"Right-click delete confirmation missing");Click(extra.Buttons["modal:confirm"]);Assert(!new PresetStore(Program.DataFolder).Items.Any(x=>x.Name=="临时预设"),"Preset delete failed");extra.Close();window.Activate();
                });
                Test("live 90-frame adjustment at 4096 without decode/JPEG/preferences I/O",delegate{
                    window.ShowHome();window.EnterEditor(1);Click(window.Buttons["section:frame"]);window.ShadowSwitch.IsChecked=true;window.BatchLongEdge=4096;window.Changed();WaitRender(window);int decodes=window.PreviewDecodeCount,estimates=window.EstimateCount,writes=window.PreferencesWriteCount;long frames=window.PreviewImage.RenderCount;var elapsed=new List<double>();var draws=new List<double>();byte[] start=PreviewPixels(window,null);
                    for(int i=0;i<90;i++){var watch=Stopwatch.StartNew();Set(window,"margin",40+i%70);Set(window,"border",i%30);Set(window,"shadow",20+i%30);Set(window,"angle",i*4);elapsed.Add(watch.Elapsed.TotalMilliseconds);draws.Add(window.PreviewImage.LastRenderMilliseconds);Await(Task.Delay(16));if(i%18==0)PreviewPixels(window,"FilmFrame-Windows-live-"+i.ToString("000"));}
                    byte[] end=PreviewPixels(window,null);long painted=window.PreviewImage.RenderCount-frames;Assert(!start.SequenceEqual(end)&&painted>=30,"Preview deferred to release");Assert(window.PreviewImage.LastRenderedSettings.Angle==window.Values.Angle,"Stale preview");Assert(window.PreviewDecodeCount==decodes&&window.EstimateCount==estimates&&window.PreferencesWriteCount==writes,"Interaction did expensive I/O");elapsed.Sort();draws.Sort();double p95=elapsed[85],draw95=draws[85];Assert(p95<150,"UI blocks live adjustment");performance.Add("90 adjustments at 4096, retained preview. Frames="+painted+", control P95="+p95.ToString("0.00")+" ms, draw P95="+draw95.ToString("0.00")+" ms.");performance.Add("Extra photo decode / JPEG encode / settings writes during adjustments: 0 / 0 / 0.");WaitRender(window);Capture(window,"FilmFrame-Windows-live-final");window.BatchLongEdge=1080;window.Changed();
                });
                Test("preview remains live while size-estimate worker is occupied",delegate{
                    WaitRender(window);var gate=(SemaphoreSlim)typeof(MainWindow).GetField("renderGate",BindingFlags.NonPublic|BindingFlags.Instance).GetValue(window);gate.Wait();Task pending=null;try{pending=window.RenderCurrent();Set(window,"angle",75);Await(Task.Delay(40));PreviewPixels(window,null);Assert(window.PreviewImage.LastRenderedSettings.Angle==75,"Estimate blocks preview");}finally{gate.Release();}Await(pending);WaitRender(window);
                });
                Test("clear dialog retains matching corners and cancellation preserves photos",delegate{
                    window.ShowClear();Assert(window.Buttons["modal:cancel"].Style==window.Buttons["modal:confirm"].Style,"Mismatched styles");Capture(window,"FilmFrame-Windows-clear");Click(window.Buttons["modal:cancel"]);Assert(window.Photos.Count==2,"Cancel cleared");
                });
                Test("stop and close during export wait for decision without deleting completed files",delegate{
                    var task=window.ExportAll(Path.Combine(folder,"stop-export"));Click(window.ExportButton);Await(Task.Delay(120));Assert(window.Busy&&!task.IsCompleted,"Stop confirmation raced");Capture(window,"FilmFrame-Windows-stop");Click(window.Buttons["modal:confirm"]);Await(task);
                    Assert(window.Photos.Count+Directory.GetFiles(Path.Combine(folder,"stop-export"),"*.jpg").Length==2,"Stopped batch did not keep pending photos");
                    window.HideModal();Await(window.AddPaths(new[]{landscape,portrait}));bool closed=false;EventHandler handler=delegate{closed=true;};window.Closed+=handler;task=window.ExportAll(Path.Combine(folder,"close-export"));Click(window.Buttons["window:close"]);Assert(!closed&&window.Busy,"Abrupt close");Click(window.Buttons["modal:confirm"]);Await(task);window.HideModal();window.Closed-=handler;Await(window.AddPaths(new[]{landscape,portrait}));
                });
                Test("partial failure keeps only failed photos on request, with their edits",delegate{
                    string damaged=Path.Combine(folder,"failed-export.png");
                    File.Copy(portrait,damaged);
                    var extra=new MainWindow(true);
                    extra.Show();
                    extra.EnterEditor(0);
                    Await(extra.AddPaths(new[]{landscape,damaged}));
                    extra.SelectPhoto(1);
                    extra.Values.Margin=15;
                    extra.Changed();
                    File.WriteAllText(damaged,"test fixture made unreadable");
                    string target=Path.Combine(folder,"partial-export");
                    Await(extra.ExportAll(target));
                    Assert(Directory.GetFiles(target,"*.jpg").Length==1&&extra.Photos.Count==2,"A failed export dropped another photo");
                    Capture(extra,"FilmFrame-Windows-export-failed");
                    Click(extra.Buttons["export:keep-failed"]);
                    Assert(extra.Photos.Count==1&&extra.Photos[0].Path==damaged&&extra.Values.Margin==15,"Failed photo or its edits were lost");
                    extra.Close();
                    window.SaveSettings();
                    window.Activate();
                });
                Test("camera panel geometry, 21 shared models and five renderable backgrounds",delegate{
                    Assert(CameraFrame.Models.Length==21&&CameraFrame.Models[0].Name=="Sony α7R IV","Model list differs from Android");
                    foreach(int edge in new[]{1080,2160,4096})foreach(var size in new[]{new System.Drawing.Size(1200,800),new System.Drawing.Size(800,1200),new System.Drawing.Size(1000,1000),new System.Drawing.Size(4000,400),new System.Drawing.Size(400,4000)}){
                        var layout=CameraFrame.Layout(size,edge);
                        var f=layout.Frame;
                        bool vertical=size.Height>size.Width;
                        Assert(Math.Max(layout.Canvas.Width,layout.Canvas.Height)==edge,"Camera export edge");
                        Assert(vertical?f.X>0&&f.Y==0:f.X==0&&f.Y>0,"Camera on wrong side");
                        Assert(Math.Abs(f.Width-f.Height*size.Width/(double)size.Height)<=6,"Full photo panel distorted");
                        foreach(var model in CameraFrame.Models){
                            var cameraArea=new Rect(0,0,vertical?f.X:layout.Canvas.Width,vertical?layout.Canvas.Height:f.Y);
                            double width;
                            var transform=new MatrixTransform(CameraFrame.Placement(model,cameraArea,vertical,Settings.Defaults(CameraFrame.Mode),out width));
                            var screen=transform.TransformBounds(model.Screen);
                            Assert(cameraArea.Contains(screen),"LCD escapes camera panel");
                            Assert(vertical?transform.Matrix.M12<0:transform.Matrix.M12==0,"Right-hand grip rotation incorrect");
                        }
                    }
                    using(var source=Renderer.Load(landscape,1600)){
                        var s=Settings.Defaults(CameraFrame.Mode);
                        for(int model=0;model<CameraFrame.Models.Length;model++){
                            s.BodyModel=model;
                            byte[] previous=null;
                            for(int background=0;background<CameraFrame.Backgrounds.Length;background++){
                                s.BodyBackground=background;
                                using(var rendered=Renderer.Render(source,s,1080)){
                                    if(background<2)rendered.Save(Path.Combine(folder,"body-"+model+"-"+background+".png"),ImageFormat.Png);
                                    var pixel=rendered.GetPixel(3,3);
                                    if(background==CameraFrame.White)Assert(pixel.R==255&&pixel.G==255&&pixel.B==255,"White background not white");
                                    var bytes=Renderer.Jpeg(rendered,90);
                                    Assert(previous==null||!previous.SequenceEqual(bytes),"Material did not change result");
                                    previous=bytes;
                                }
                            }
                        }
                    }
                });
                Test("camera editor dropdown, live settings, preload, independent edits and actual mixed JPG export",delegate{
                    window.ShowHome();Click(window.Buttons["home:3"]);Assert(window.Values.BodyModel==-1&&window.Values.BodyBackground==CameraFrame.Frosted&&!window.SettingsScroll.IsVisible,"Camera defaults");
                    window.SelectPhoto(0);WaitRender(window);
                    Click(window.Buttons["preview:choose"]);Pump();Assert(window.modelPopup.IsOpen,"Preview chooser");window.modelPopup.IsOpen=false;Pump();
                    Assert(!Slider(window,"body:size").IsEnabled,"Size needs selection");Capture(window,"camera-empty-landscape");
                    window.SelectPhoto(1);WaitRender(window);Capture(window,"camera-empty");
                    window.ShowExportSettings();Pump();Assert(window.Selected==0&&window.modelPopup.IsOpen,"Missing camera export guard");
                    window.modelPopup.IsOpen=false;WaitRender(window);
                    foreach(string section in new[]{"body","desk","params"}){
                        var nav=(StackPanel)window.Buttons["section:"+section].Content;
                        Assert((nav.Children[0] as System.Windows.Controls.Image).Source is DrawingImage,"Camera navigation icon missing");
                    }
                    Click(window.Buttons["body:model"]);Pump();
                    Assert(window.modelPopup.IsOpen,"Missing camera dropdown");
                    Assert(window.Buttons["body:model:0"].IsVisible,"Initial model column missing");
                    var view=(FrameworkElement)window.modelPopup.Child;
                    var shot=new RenderTargetBitmap((int)Math.Ceiling(view.ActualWidth),(int)Math.Ceiling(view.ActualHeight),96,96,PixelFormats.Pbgra32);
                    shot.Render(view);var png=new PngBitmapEncoder();png.Frames.Add(BitmapFrame.Create(shot));
                    using(var stream=File.Create(Path.Combine(folder,"camera-menu.png")))png.Save(stream);
                    Click(window.Buttons["body:brand:4"]);Pump();Click(window.Buttons["body:model:20"]);WaitRender(window);Assert(window.Values.BodyModel==20,"Canon");Capture(window,"canon");Click(window.Buttons["body:model"]);Pump();Click(window.Buttons["body:brand:0"]);Pump();Click(window.Buttons["body:model:8"]);Pump();Click(window.Buttons["body:color:9"]);Pump();Assert(window.Values.BodyModel==9,"Silver finish");
                    Click(window.Buttons["body:model"]);Pump();Assert(window.Buttons["body:model:8"].IsVisible&&!window.Buttons["body:color:9"].IsVisible,"Silver should reopen with two columns");Click(window.Buttons["body:brand:1"]);Pump();
                    Click(window.Buttons["body:model:2"]);Pump();
                    Assert(!window.modelPopup.IsOpen,"Dropdown not closed");
                    Click(window.Buttons["body:model"]);Pump();Assert(window.Buttons["body:model:2"].IsVisible,"Nikon not restored");Click(window.Buttons["body:model:2"]);Pump();
                    Set(window,"body:size",81);Set(window,"body:y",43);WaitRender(window);
                    Click(window.Buttons["section:desk"]);Click(window.Buttons["body:finish:1"]);
                    Assert(!Slider(window,"body:light").IsVisible,"White background should hide lighting");
                    Click(window.Buttons["body:finish:0"]);Set(window,"body:light",46);Set(window,"body:shade",62);
                    Click(window.Buttons["section:params"]);var info=Descendants(window.Root).OfType<ToggleButton>().Single(t=>Equals(t.Tag,"body:info"));
                    info.IsChecked=true;Pump();Assert(window.Values.ShowParams&&window.Values.ParamSize==80,"Params defaults");
                    Set(window,"body:font",55);Set(window,"body:inset",0);Assert(window.Values.ParamInset==0,"Label inset");
                    for(int k=0;k<3;k++)Descendants(window.Root).OfType<TextBox>().Single(t=>Equals(t.Tag,"body:param:"+k)).Text=new[]{"4","1/90","100"}[k];
                    Assert(CameraFrame.Parameters(window.Values,null)=="f/4 · 1/90 s · ISO 100","Manual exposure");
                    WaitRender(window);Capture(window,"FilmFrame-Windows-camera-desk");
                    Click(window.Buttons["body:style:1"]);Set(window,"body:font",90);Set(window,"body:inset",45);
                    for(int k=3;k<6;k++)Descendants(window.Root).OfType<TextBox>().Single(t=>Equals(t.Tag,"body:param:"+k)).Text=new[]{"20","20-70 F4 G","福建 · 厦门"}[k-3];
                    WaitRender(window);Capture(window,"card-style");
                    Assert(window.Values.InfoCard&&window.Values.Focal=="20","Info card not applied");
                    var other=window.StateFor(window.Photos[1]);
                    Assert(other.BodyModel==-1,"Unrecognized photo");
                    window.SyncPhotos();
                    Assert(window.StateFor(window.Photos[1]).BodyModel==-1,"Sync assigned an unknown camera");
                    other=window.StateFor(window.Photos[1]);
                    other.BodyModel=CameraFrame.Detect(new CameraData{Make="SONY",Model="DSC-RX100M6"});
                    other.Place="上海";other.Iso="800";other.Lens="24-200";other.Focal="24";other.Exposure="1/125";other.Aperture="2.8";
                    window.SyncPhotos();Await(window.PreloadNeighbors());int hits=window.PreviewCacheHits;
                    var paramsPane=window.SettingsScroll;
                    var lensInput=Descendants(window.Root).OfType<TextBox>().Single(t=>Equals(t.Tag,"body:param:4"));
                    window.SelectPhoto(1);WaitRender(window);
                    Assert(paramsPane==window.SettingsScroll&&lensInput.Text=="24-200","Camera fields were stale or rebuilt");
                    Assert(window.Values.InfoCard&&window.Values.ShowParams&&window.Values.Place=="上海"&&window.Values.Iso=="800"&&window.Values.Lens=="24-200"&&window.Values.Focal=="24"&&window.Values.Exposure=="1/125"&&window.Values.Aperture=="2.8"&&window.PreviewCacheHits>hits&&window.Values.BodyModel==1&&window.Values.BodySize==81&&window.Values.BodyY==43&&window.Values.BodyLight==46&&window.Values.BodyShade==62,"Camera sync or preload did not work");
                    Click(window.Buttons["section:desk"]);Click(window.Buttons["body:finish:3"]);Click(window.Buttons["section:body"]);
                    Click(window.Buttons["body:model"]);Click(window.Buttons["body:brand:2"]);Click(window.Buttons["body:model:5"]);
                    WaitRender(window);Capture(window,"FilmFrame-Windows-camera-body");
                    window.SelectPhoto(0);WaitRender(window);
                    Assert(window.Values.BodyModel==2&&window.Values.BodyBackground==CameraFrame.Frosted,"Camera edits leaked between photos");
                    string target=Path.Combine(folder,"camera-export");
                    window.BatchLongEdge=2160;
                    Await(window.ExportAll(target));
                    var jpgs=Directory.GetFiles(target,"*.jpg").OrderBy(file=>file).ToArray();
                    Assert(jpgs.Length==2,"Camera batch did not export each photo");
                    for(int i=0;i<2;i++){
                        using(var jpeg=System.Drawing.Image.FromFile(jpgs[i]))Assert(jpeg.RawFormat.Guid==ImageFormat.Jpeg.Guid&&jpeg.Size==(i==0?new System.Drawing.Size(1620,2160):new System.Drawing.Size(2160,1620)),"Camera JPG orientation or dimensions");
                        File.Copy(jpgs[i],Path.Combine(folder,i==0?"camera-landscape.jpg":"camera-portrait.jpg"));
                    }
                    window.HideModal();window.BatchLongEdge=1080;
                });
                Test("remove and clear queue preserve original files and empty dash",delegate{
                    window.RemovePhoto(0);Assert(window.Photos.Count==1&&!window.Buttons["sync:all"].IsEnabled,"Single sync enabled");window.ShowClear();Click(window.Buttons["modal:confirm"]);Assert(window.Photos.Count==0&&File.Exists(landscape)&&File.Exists(portrait)&&window.Summary.Text=="—","Clear destroyed source");
                });
                Test("cold launch resets edits and keeps named presets / export destination",delegate{
                    var probe=new MainWindow(true);
                    try{
                        probe.Show();probe.EnterEditor(CameraFrame.Mode);
                        probe.Values.BodyModel=3;probe.Changed();
                        Await(probe.AddPaths(new[]{Path.Combine(folder,"camera-canon.jpg"),Path.Combine(folder,"camera-sony.jpg")}));
                        Assert(probe.Values.BodyModel==3&&probe.StateFor(probe.Photos[1]).BodyModel==0,"First manual model or next EXIF lost");
                        probe.EnterEditor(2);Click(probe.Buttons["section:color"]);WaitRender(probe);
                        Assert(!Descendants(probe.SettingsScroll).OfType<Button>().Any(b=>Convert.ToString(b.Content).Contains("保存预设")),"Color preset still visible");
                        Assert(Descendants(probe.SettingsScroll).OfType<TextBlock>().Any(t=>t.Text.Contains("2026.10.29 12:34")),"Missing EXIF date");
                        Capture(probe,"color-summary");
                    }finally{probe.Close();}
                    string saved=window.OutputFolder;window.Values.Margin=22;window.SaveSettings();var second=new MainWindow(true);second.Show();Pump();Assert(second.HomeVisible&&second.Values.Margin==2&&second.OutputFolder==saved&&new PresetStore(Program.DataFolder).Items.Count==2,"Cold launch state incorrect");second.Close();window.Activate();
                });
                Test("one second splash title at 2/5 version at 3/4",delegate{
                    window.ShowHome();window.ShowSplash();foreach(int ms in new[]{220,500,900}){Await(Task.Delay(ms==220?220:ms==500?280:400));Capture(window,"FilmFrame-Windows-intro-"+ms.ToString("000"));}Await(Task.Delay(180));Assert(window.HomeVisible,"Splash did not return home");
                });
                File.WriteAllLines(Path.Combine(folder,"test-results.txt"),results.Concat(new[]{"",results.Count+" tests passed. Native Windows WPF rendering and real JPG encoding."}));File.WriteAllLines(Path.Combine(folder,"performance.txt"),performance);window.Close();return 0;
            }catch(Exception error){results.Add("FAIL  "+error);File.WriteAllLines(Path.Combine(folder,"test-results.txt"),results);File.WriteAllLines(Path.Combine(folder,"performance.txt"),performance);if(window!=null)Capture(window,"FilmFrame-Windows-failure");return 1;}
        }
    }
}

