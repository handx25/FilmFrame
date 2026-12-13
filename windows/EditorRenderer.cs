using System;
using System.IO;
using System.Linq;
using System.Text;
using System.Globalization;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using DColor=System.Drawing.Color;
using WColor=System.Windows.Media.Color;
using Size=System.Drawing.Size;
using Brush=System.Windows.Media.Brush;
using Brushes=System.Windows.Media.Brushes;
using Point=System.Windows.Point;

namespace FilmFrame {
    public sealed class CameraData {
        public string Make="",Model="",Focal="",Aperture="",Exposure="",Iso="",Date="";
        static string Clean(string text){return System.Text.RegularExpressions.Regex.Replace(text??"",@"[\x00-\x20]+"," ").Trim();}
        public string Camera {get {if(Make.Length==0)return Model;if(Model.Length==0||Model.Equals(Make,StringComparison.OrdinalIgnoreCase))return Make;return Model.StartsWith(Make,StringComparison.OrdinalIgnoreCase)?Model:Make+"  "+Model;}}
        public string Parameters {get{return string.Join("   ",new[]{Focal,Aperture,Exposure,Iso}.Where(x=>!string.IsNullOrWhiteSpace(x)).ToArray());}}
        public CameraData Resolve(Settings s){return !s.CameraCustom?this:new CameraData{Make=Clean(s.Make),Model=Clean(s.Model),Focal=Unit(s.Focal,"mm",0),Aperture=Unit(s.Aperture,"f/",1),Exposure=Unit(s.Exposure,"s",0),Iso=Unit(s.Iso,"ISO",1),Date=Date};}
        static string Unit(string x,string unit,int prefix){x=Clean(x);if(x.Length==0)return "";if(x.IndexOf(unit,StringComparison.OrdinalIgnoreCase)>=0)return x;return prefix==1?unit+x:x+unit;}
        public static CameraData Read(string path){var result=new CameraData();if(string.IsNullOrEmpty(path))return result;
            try {using(var stream=File.OpenRead(path))using(var image=System.Drawing.Image.FromStream(stream,false,false)) {
                Func<int,byte[]> raw=id=>{try{return image.GetPropertyItem(id).Value;}catch{return new byte[0];}};
                Func<int,string> text=id=>Clean(Encoding.UTF8.GetString(raw(id)));
                Func<int,double> number=id=>{var b=raw(id);if(b.Length>=8){uint denominator=BitConverter.ToUInt32(b,4);return denominator==0?0:BitConverter.ToUInt32(b,0)/(double)denominator;}if(b.Length>=2)return BitConverter.ToUInt16(b,0);return 0;};
                Func<double,string> n=x=>x.ToString("0.#",CultureInfo.InvariantCulture);
                result.Make=text(0x10f);result.Model=text(0x110);double f=number(0x920a),a=number(0x829d),e=number(0x829a),iso=number(0x8827);
                result.Focal=f>0?n(f)+"mm":"";result.Aperture=a>0?"f/"+n(a):"";result.Iso=iso>0?"ISO"+n(iso):"";
                if(e>0){long denominator=(long)Math.Round(1/e);result.Exposure=e<1&&denominator>0&&Math.Abs(1.0/denominator-e)<e*.03?"1/"+denominator+"s":n(e)+"s";}
                string time=text(0x9003);if(time.Length==0)time=text(0x132);DateTime date;if(DateTime.TryParseExact(time,"yyyy:MM:dd HH:mm:ss",CultureInfo.InvariantCulture,DateTimeStyles.None,out date))result.Date=date.ToString("yyyy.MM.dd HH:mm",CultureInfo.InvariantCulture);
            }}catch{}
            return result;
        }
    }
    public sealed class EditLayout {
        public Size Canvas;public FrameRect Frame;public double Unit;
    }
    // Geometry, typography, masks and placement are shared by the retained preview and JPEG render.
    public static class EditorRenderer {
        static int Round(double n){return Math.Max(1,(int)Math.Floor(n+.5));}
        public static double[] Margins(Size source,Settings s) {
            double x=s.Margin,y=s.VerticalMargin,u=Math.Min(source.Width,source.Height)/100.0;
            if(s.RatioLocked){var d=Renderer.Dimensions(s.Ratio,100000);double r=d.Width/(double)d.Height,b=Math.Min(x,y);x=b;y=b;if((source.Width+2*x*u)/(source.Height+2*y*u)>r)y=((source.Width+2*x*u)/r-source.Height)/2/u;else x=((source.Height+2*y*u)*r-source.Width)/2/u;}
            return new[]{x,y};
        }
        public static EditLayout Layout(Size photo,Settings s,int edge){
            if(s.Mode==CameraFrame.Mode)return CameraFrame.Layout(photo,edge);
            int sw=photo.Width,sh=photo.Height;double unit=Math.Min(sw,sh),scale;Size size;FrameRect frame;
            if(s.Mode==0){
                var margins=Margins(photo,s);
                double width=sw+unit*margins[0]/50, height=sh+unit*margins[1]/50;
                scale=edge/Math.Max(width,height);
                size=s.RatioLocked?Renderer.Dimensions(s.Ratio,edge):new Size(Round(width*scale),Round(height*scale));
                if(s.ShadowEnabled&&s.ShadowSize>0){
                    int reserve=(int)Math.Ceiling((s.ShadowSize*1.75+.2)*Math.Min(size.Width,size.Height)/100);
                    int left=(size.Width-Math.Min(size.Width,Round(sw*scale)))/2;
                    int top=(size.Height-Math.Min(size.Height,Round(sh*scale)))/2;
                    int horizontal=Math.Max(left,Math.Min(reserve,(size.Width-1)/2));
                    int vertical=Math.Max(top,Math.Min(reserve,(size.Height-1)/2));
                    if(horizontal!=left||vertical!=top){
                        double fitWidth=size.Width-2*horizontal;
                        double fitHeight=size.Height-2*vertical;
                        scale=Math.Min(scale,Math.Min(fitWidth/sw,fitHeight/sh));
                    }
                }
                int pw=Math.Min(size.Width,Round(sw*scale)), ph=Math.Min(size.Height,Round(sh*scale));
                frame=new FrameRect{X=(size.Width-pw)/2,Y=(size.Height-ph)/2,Width=pw,Height=ph};
            }
            else if(s.Mode==1){size=new Size(edge,edge);double mx=s.Margin,my=Math.Max(mx,s.WatermarkMode==0?0:10);if(s.ShadowEnabled&&s.ShadowSize>0){mx=Math.Max(mx,s.ShadowSize*1.75+.2);my=Math.Max(my,s.ShadowSize*1.75+.2);}int border=s.BorderEnabled?(int)Math.Floor(edge*s.Border/100+.5):0,aw=Math.Max(1,edge-2*((int)Math.Floor(edge*mx/100+.5)+border)),ah=Math.Max(1,edge-2*((int)Math.Floor(edge*my/100+.5)+border));scale=Math.Min(aw/(double)sw,ah/(double)sh);int pw=Math.Min(aw,Round(sw*scale)),ph=Math.Min(ah,Round(sh*scale));frame=new FrameRect{X=(edge-pw)/2,Y=(edge-ph)/2,Width=pw,Height=ph,Border=border};}
            else {double w=sw+.08*unit,h=sh+.51*unit;scale=edge/Math.Max(w,h);size=new Size(Round(w*scale),Round(h*scale));int pw=Round(sw*scale),ph=Round(sh*scale);frame=new FrameRect{X=(size.Width-pw)/2,Y=Round(unit*scale*.25),Width=pw,Height=ph};}
            return new EditLayout{Canvas=size,Frame=frame,Unit=unit*scale};
        }
        public static WColor[] Palette(Bitmap image){
            var bins=new SortedDictionary<int,double[]>();int w=Math.Min(64,image.Width),h=Math.Min(64,image.Height);
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){var c=image.GetPixel(Math.Min(image.Width-1,(int)((x+.5)*image.Width/w)),Math.Min(image.Height-1,(int)((y+.5)*image.Height/h)));double alpha=c.A/255.0;int r=(int)Math.Round(c.R*alpha+255*(1-alpha)),g=(int)Math.Round(c.G*alpha+255*(1-alpha)),b=(int)Math.Round(c.B*alpha+255*(1-alpha)),key=(r>>4)<<8|(g>>4)<<4|b>>4;double[] bin;if(!bins.TryGetValue(key,out bin)){bin=new double[4];bins[key]=bin;}bin[0]+=r;bin[1]+=g;bin[2]+=b;bin[3]++;}
            var points=bins.Values.Select(b=>new[]{b[0]/b[3],b[1]/b[3],b[2]/b[3],b[3]}).ToArray();int k=Math.Min(5,points.Length);var centers=new double[k][];var first=points.OrderByDescending(b=>b[3]).First();centers[0]=first.Take(3).ToArray();
            for(int i=1;i<k;i++){int n=i;var pick=points.OrderByDescending(p=>Enumerable.Range(0,n).Min(j=>Distance(p,centers[j]))*Math.Sqrt(p[3])).First();centers[i]=pick.Take(3).ToArray();}
            var populations=new double[k];for(int iteration=0;iteration<10;iteration++){var sums=Enumerable.Range(0,k).Select(i=>new double[4]).ToArray();foreach(var p in points){int j=Enumerable.Range(0,k).OrderBy(i=>Distance(p,centers[i])).First();for(int c=0;c<3;c++)sums[j][c]+=p[c]*p[3];sums[j][3]+=p[3];}for(int j=0;j<k;j++){populations[j]=sums[j][3];if(sums[j][3]>0)for(int c=0;c<3;c++)centers[j][c]=sums[j][c]/sums[j][3];}}
            var order=Enumerable.Range(0,k).OrderByDescending(i=>populations[i]).ToArray();return Enumerable.Range(0,5).Select(i=>{var c=centers[order[i%k]];return WColor.FromRgb((byte)Math.Round(c[0]),(byte)Math.Round(c[1]),(byte)Math.Round(c[2]));}).ToArray();
        }
        static double Distance(double[] a,double[] b){return Math.Pow(a[0]-b[0],2)*.30+Math.Pow(a[1]-b[1],2)*.59+Math.Pow(a[2]-b[2],2)*.11;}
        public static FormattedText Text(string text,double size,Brush brush,bool bold){return new FormattedText(text??"",CultureInfo.InvariantCulture,FlowDirection.LeftToRight,new Typeface(Program.Font,FontStyles.Normal,bold?FontWeights.SemiBold:FontWeights.Normal,FontStretches.Normal),Math.Max(.1,size),brush,1.0);}
        static string Clean(string text){return System.Text.RegularExpressions.Regex.Replace(text??"",@"\s+"," ").Trim();}
        static Rect InkBounds(FormattedText text){var bounds=text.BuildGeometry(new Point()).Bounds;return bounds.IsEmpty?new Rect(0,0,text.Width,text.Height):bounds;}
        static void Label(DrawingContext dc,string value,double x,double y,double size,double max,Brush color,bool right){
            value=Clean(value);if(value.Length==0)return;var text=Text(value,size,color,false);var bounds=InkBounds(text);
            if(bounds.Width>max){text=Text(value,size*max/bounds.Width,color,false);bounds=InkBounds(text);}
            dc.DrawText(text,new Point(right?x-bounds.Right:x-bounds.Left,y));
        }
        public sealed class ColorLine {public string Value;public double Top,Size,MaxWidth;public bool Primary;}
        public static ColorLine[] ColorLines(EditLayout layout,Settings settings,CameraData original){
            if(!settings.ColorCamera)return new ColorLine[0];var data=(original??new CameraData()).Resolve(settings);double unit=layout.Unit,width=layout.Frame.Width*.53;
            string camera=Clean(data.Camera),film=settings.CameraCustom?Clean(settings.FilmName):"";double primarySize=unit*.045;
            foreach(string value in new[]{camera,film})if(value.Length>0){var text=Text(value,unit*.045,Brushes.Black,false);if(InkBounds(text).Width>width)primarySize=Math.Min(primarySize,unit*.045*width/InkBounds(text).Width);}
            var lines=new List<ColorLine>();double top=layout.Frame.Y+layout.Frame.Height+unit*.058;
            foreach(var item in new[]{new ColorLine{Value=camera,Size=primarySize,Primary=true},new ColorLine{Value=Clean(data.Parameters),Size=unit*.025,Primary=false},new ColorLine{Value=film,Size=primarySize,Primary=true}}){
                if(item.Value.Length==0)continue;item.Top=top;item.MaxWidth=item.Primary||lines.Count==0?width:layout.Frame.Width;
                var text=Text(item.Value,item.Size,Brushes.Black,false);if(InkBounds(text).Width>item.MaxWidth)item.Size*=item.MaxWidth/InkBounds(text).Width;
                top+=Text(item.Value,item.Size,Brushes.Black,false).Height+unit*.018;lines.Add(item);
            }
            return lines.ToArray();
        }
        public static Rect WatermarkBounds(EditLayout layout,Settings s,BitmapSource stamp,out FormattedText text){
            text=null;var size=layout.Canvas;double shorter=Math.Min(size.Width,size.Height),w,h,target=shorter*s.WatermarkSize/100.0;
            if(s.WatermarkMode==0)return Rect.Empty;
            if(s.WatermarkMode==2){if(stamp==null)return Rect.Empty;double scale=Math.Min(target/stamp.PixelWidth,shorter*.35/stamp.PixelHeight);w=stamp.PixelWidth*scale;h=stamp.PixelHeight*scale;}
            else {string content=Clean(s.WatermarkText);if(content.Length==0)return Rect.Empty;var color=s.WatermarkColor==1?Brushes.White:Brushes.Black;var measure=Text(content,shorter*.045,color,s.WatermarkBold);text=Text(content,Math.Min(shorter*.28,shorter*.045*Math.Max(1,target-2)/Math.Max(1,measure.Width)),color,s.WatermarkBold);w=text.Width;h=text.Height;}
            double x=(size.Width-w)*s.WatermarkX/100,y=(size.Height-h)*s.WatermarkY/100;
            if(s.Mode==1){var f=layout.Frame;double top=f.Y+f.Height+f.Border+1,band=size.Height-top;if(band<=1)return Rect.Empty;double scale=Math.Min(1,Math.Min(f.Width/w,band*.8/h));w*=scale;h*=scale;int col=s.WatermarkPosition%3;x=col==0?f.X:col==1?(size.Width-w)/2:f.X+f.Width-w;y=size.Height-h-(band-h)*s.WatermarkMargin/100;}
            return new Rect(x,y,w,h);
        }
        internal static void Draw(DrawingContext dc,BitmapSource source,Settings s,EditLayout layout,BitmapSource frost,BitmapSource stamp,CameraData metadata,WColor[] palette,BitmapSource shadow,Rect shadowBounds,CameraFrame.Materials camera=null){
            if(s.Mode==CameraFrame.Mode){CameraFrame.Draw(dc,source,s,layout,frost,camera);return;}
            var size=layout.Canvas;var f=layout.Frame;var photo=new Rect(f.X,f.Y,f.Width,f.Height);double radius=Math.Min(f.Width,f.Height)*s.Corner/100;
            var canvas=new Rect(0,0,size.Width,size.Height);dc.PushClip(new RectangleGeometry(canvas));dc.DrawRectangle(s.Mode==0&&s.Background==1?Brushes.Black:Brushes.White,null,canvas);
            if(s.Mode==0&&s.Background==2&&frost!=null)dc.DrawImage(frost,canvas);
            if(s.Mode!=2&&s.ShadowEnabled&&s.ShadowSize>0&&shadow!=null)dc.DrawImage(shadow,shadowBounds);
            if(s.Mode==1&&f.Border>0)dc.DrawRoundedRectangle(s.BorderColor==0?Brushes.Black:Brushes.White,null,new Rect(f.X-f.Border,f.Y-f.Border,f.Width+2*f.Border,f.Height+2*f.Border),radius>0?radius+f.Border:0,radius>0?radius+f.Border:0);
            dc.PushClip(new RectangleGeometry(photo,radius,radius));dc.DrawRectangle(Brushes.White,null,photo);dc.DrawImage(source,photo);dc.Pop();
            if(s.Mode==2){double u=layout.Unit,x=f.X,y=f.Y+f.Height+u*.06;var ink=new SolidColorBrush(WColor.FromRgb(29,40,33));var muted=new SolidColorBrush(WColor.FromRgb(140,145,140));var data=(metadata??new CameraData()).Resolve(s);
                bool hasTitle=Clean(s.ColorTitle).Length>0;
                if(hasTitle)Label(dc,s.ColorTitle,x,u*.075,u*.064,f.Width,ink,false);
                if(s.ColorDate&&data.Date.Length>0)Label(dc,"PHOTOGRAPHED IN : "+data.Date,x,u*(hasTitle?.160:.075),u*.025,f.Width,muted,false);
                double bar=Math.Min(f.Width*.40,u*.56);for(int i=0;i<5;i++)dc.DrawRectangle(new SolidColorBrush(palette[i%palette.Length]),null,new Rect(x+bar*i/5,y,bar/5+.2,u*.04));
                foreach(var line in ColorLines(layout,s,metadata))Label(dc,line.Value,f.X+f.Width,line.Top,line.Size,line.MaxWidth,line.Primary?ink:muted,true);
            }else {
                FormattedText text;var box=WatermarkBounds(layout,s,stamp,out text);if(!box.IsEmpty){dc.PushOpacity(s.WatermarkOpacity/100.0);if(s.Mode==1)dc.PushClip(new RectangleGeometry(new Rect(0,f.Y+f.Height+f.Border+1,size.Width,Math.Max(0,size.Height-f.Y-f.Height-f.Border-1))));
                    if(s.WatermarkMode==2)dc.DrawImage(stamp,box);else {dc.PushTransform(new TranslateTransform(box.X,box.Y));dc.PushTransform(new ScaleTransform(box.Width/text.Width,box.Height/text.Height));dc.DrawText(text,new Point());dc.Pop();dc.Pop();}
                    if(s.Mode==1)dc.Pop();dc.Pop();}
            }
            dc.Pop();
        }
        public static BitmapSource Shadow(EditLayout layout,Settings s,out Rect bounds){
            bounds=Rect.Empty;if(s.Mode>=2||!s.ShadowEnabled||s.ShadowSize<=0)return null;
            // Bounded mask, including the rounded photo silhouette, then a separable box approximation to Gaussian blur.
            var f=layout.Frame;double extent=Math.Min(layout.Canvas.Width,layout.Canvas.Height)*s.ShadowSize/100,sigma=Math.Max(.35,extent*.35),distance=extent*.7,rad=s.Angle*Math.PI/180,pad=3*sigma;
            double l=f.X-f.Border+Math.Cos(rad)*distance,t=f.Y-f.Border+Math.Sin(rad)*distance,w=f.Width+2*f.Border,h=f.Height+2*f.Border;
            bounds=new Rect(l-pad,t-pad,w+2*pad,h+2*pad);double scale=Math.Min(1,384/Math.Max(bounds.Width,bounds.Height));int bw=Round(bounds.Width*scale),bh=Round(bounds.Height*scale);var visual=new DrawingVisual();
            using(var dc=visual.RenderOpen()){double corner=Math.Min(f.Width,f.Height)*s.Corner/100+(s.Corner>0?f.Border:0);dc.DrawRoundedRectangle(Brushes.White,null,new Rect(pad*scale,pad*scale,w*scale,h*scale),corner*scale,corner*scale);}
            var render=new RenderTargetBitmap(bw,bh,96,96,PixelFormats.Pbgra32);render.Render(visual);var pixels=new byte[bw*bh*4];render.CopyPixels(pixels,bw*4,0);int radius=Math.Max(1,(int)Math.Round(sigma*scale));
            var alpha=new byte[bw*bh];for(int i=0;i<alpha.Length;i++)alpha[i]=pixels[i*4+3];for(int pass=0;pass<3;pass++){alpha=BlurMask(alpha,bw,bh,radius,true);alpha=BlurMask(alpha,bw,bh,radius,false);}for(int i=0;i<alpha.Length;i++){pixels[i*4]=pixels[i*4+1]=pixels[i*4+2]=0;pixels[i*4+3]=(byte)(alpha[i]*140/255);}
            var result=BitmapSource.Create(bw,bh,96,96,PixelFormats.Pbgra32,null,pixels,bw*4);result.Freeze();return result;
        }
        internal static byte[] BlurMask(byte[] input,int w,int h,int radius,bool horizontal){var output=new byte[input.Length];int lines=horizontal?h:w,length=horizontal?w:h;for(int line=0;line<lines;line++){int start=horizontal?line*w:line,step=horizontal?1:w,sum=0;for(int i=-radius;i<=radius;i++)sum+=input[start+Math.Max(0,Math.Min(length-1,i))*step];for(int i=0;i<length;i++){output[start+i*step]=(byte)(sum/(radius*2+1));sum+=input[start+Math.Min(length-1,i+radius+1)*step]-input[start+Math.Max(0,i-radius)*step];}}return output;}
        public static Bitmap Render(Bitmap photo,Settings s,int edge){
            var layout=Layout(s.SourceWidth>0&&s.SourceHeight>0?new Size(s.SourceWidth,s.SourceHeight):photo.Size,s,edge);var source=Renderer.ToSource(photo);BitmapSource frost=null,stamp=null;
            if(s.Mode==0&&s.Background==2)using(var b=Renderer.Frost(photo,layout.Canvas,s.FrostBlur))frost=Renderer.ToSource(b);
            CameraFrame.Materials camera=null;
            if(s.Mode==CameraFrame.Mode){
                camera=CameraFrame.Load(s,false,edge);
                if(s.BodyBackground==CameraFrame.Frosted)frost=CameraFrame.Backdrop(photo,layout.Frame.X>0);
            }
            if(s.WatermarkMode==2&&s.Mode<2){if(!File.Exists(s.StampPath))throw new IOException("图片水印无法读取，请重新导入");using(var b=Renderer.Load(s.StampPath,2048))stamp=Renderer.ToSource(b);}
            Rect bounds;var shadow=Shadow(layout,s,out bounds);var visual=new DrawingVisual();using(var dc=visual.RenderOpen())Draw(dc,source,s,layout,frost,stamp,s.Mode==2?CameraData.Read(s.SourcePath):null,s.Mode==2?Palette(photo):new[]{Colors.Gray},shadow,bounds,camera);
            var image=new RenderTargetBitmap(layout.Canvas.Width,layout.Canvas.Height,96,96,PixelFormats.Pbgra32);image.Render(visual);var converted=new FormatConvertedBitmap(image,PixelFormats.Bgra32,null,0);var result=new Bitmap(image.PixelWidth,image.PixelHeight,System.Drawing.Imaging.PixelFormat.Format32bppArgb);var data=result.LockBits(new Rectangle(0,0,result.Width,result.Height),ImageLockMode.WriteOnly,result.PixelFormat);try{converted.CopyPixels(Int32Rect.Empty,data.Scan0,data.Stride*data.Height,data.Stride);}finally{result.UnlockBits(data);}return result;
        }
    }
}
