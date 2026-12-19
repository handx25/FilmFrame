using System;
using System.IO;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;
using System.Linq;
using System.Windows.Media.Imaging;

namespace FilmFrame {
    public class Settings {
        public int Mode=0,SourceWidth,SourceHeight;
        public bool ShowParams,InfoCard;
        public string Lens="",Place="";
        public int ParamSize=80,ParamInset=500;
        public int BodyModel=-1, BodyBackground=CameraFrame.Frosted;
        public double BodySize=65, BodyY=50, BodyLight=70, BodyShade=50;
        public double Margin=2, VerticalMargin=2, Corner=0, Border=.6, ShadowSize=4;
        public int Angle=45, Ratio=0, Background=0, BorderColor=0, LongEdge=2160, Quality=90, FrostBlur=50;
        public bool BorderEnabled=false, ShadowEnabled=false, EqualBorders=true, RatioLocked=false;
        public int WatermarkMode=0, WatermarkPosition=8, WatermarkSize=28, WatermarkOpacity=80, WatermarkColor=0;
        public double WatermarkX=100,WatermarkY=100,WatermarkMargin=50;
        public bool WatermarkBold=false,CameraCustom=false,ColorCamera=true,ColorDate=true;
        public string WatermarkText="FilmFrame",StampPath="",ColorTitle="Nature's poetry";
        public string Make="",Model="",Focal="",Aperture="",Exposure="",Iso="",FilmName="";
        public string OutputFolder="",SourcePath="";
        public void CopyCameraAppearance(Settings source) {
            BodySize=source.BodySize;
            BodyY=source.BodyY;
            BodyBackground=source.BodyBackground;
            BodyLight=source.BodyLight;
            BodyShade=source.BodyShade;
            ShowParams=source.ShowParams;
            InfoCard=source.InfoCard;
            ParamSize=source.ParamSize;
            ParamInset=source.ParamInset;
        }
        public static Settings Defaults(int mode) {return new Settings {Mode=mode,Margin=mode==1?3:2,VerticalMargin=mode==1?3:2,EqualBorders=mode==0,Border=mode==1?.3:.6,BorderEnabled=mode==1};}
        public Settings Copy() { return (Settings)MemberwiseClone(); }
        public void Validate() {
            Mode=Math.Max(0,Math.Min(CameraFrame.Mode,Mode));
            ParamInset=Math.Max(0,Math.Min(500,ParamInset));
            ParamSize=Math.Max(30,Math.Min(150,ParamSize));
            BodyModel=Math.Max(-1,Math.Min(CameraFrame.Models.Length-1,BodyModel));
            BodyBackground=Math.Max(0,Math.Min(CameraFrame.Backgrounds.Length-1,BodyBackground));
            BodySize=Clamp(BodySize,35,88);BodyY=Clamp(BodyY,0,100);
            BodyLight=Clamp(BodyLight,0,100);BodyShade=Clamp(BodyShade,0,100);
            Margin=Clamp(Margin,0,1000);VerticalMargin=Clamp(VerticalMargin,0,1000);Corner=Clamp(Corner,0,50);
            Border=Clamp(Border,0,5);ShadowSize=Clamp(ShadowSize,0,10);WatermarkX=Clamp(WatermarkX,0,100);WatermarkY=Clamp(WatermarkY,0,100);WatermarkMargin=Clamp(WatermarkMargin,0,100);
            Angle=Math.Max(0,Math.Min(360,Angle));Ratio=Math.Max(0,Math.Min(7,Ratio));FrostBlur=Math.Max(0,Math.Min(100,FrostBlur));
            Background=Math.Max(0,Math.Min(2,Background));BorderColor=Math.Max(0,Math.Min(1,BorderColor));
            WatermarkMode=WatermarkMode==2?2:0;WatermarkPosition=Math.Max(0,Math.Min(8,WatermarkPosition));WatermarkSize=Math.Max(10,Math.Min(70,WatermarkSize));WatermarkOpacity=Math.Max(10,Math.Min(100,WatermarkOpacity));WatermarkColor=Math.Max(0,Math.Min(1,WatermarkColor));
            Quality=Math.Max(1,Math.Min(100,Quality));if(LongEdge!=1080&&LongEdge!=2160&&LongEdge!=4096)LongEdge=1080;
        }
        static double Clamp(double n,double a,double b) {return double.IsNaN(n)||double.IsInfinity(n)?a:Math.Max(a,Math.Min(b,n));}
    }
    public sealed class FrameRect {
        public int X,Y,Width,Height,Border;
    }
    public static class Renderer {
        public static readonly string[] Ratios = {"1:1","3:4","4:3","16:9","9:16","2:3","3:2","2.35:1"};
        static readonly int[,] proportions = {{1,1},{3,4},{4,3},{16,9},{9,16},{2,3},{3,2},{47,20}};
        static int Round(double value) { return (int)Math.Floor(value+.5); }
        public static Size Dimensions(int ratio,int edge) {
            int w=proportions[ratio,0],h=proportions[ratio,1],m=Math.Max(w,h);
            return new Size(Math.Max(1,Round(edge*w/(double)m)),Math.Max(1,Round(edge*h/(double)m)));
        }
        public static FrameRect Geometry(Size source, Size canvas, Settings s) {
            double margin=s.Margin;
            if(s.ShadowEnabled && s.ShadowSize>0) margin=Math.Max(margin,s.ShadowSize*1.75+.2);
            int min=Math.Min(canvas.Width,canvas.Height), b=s.BorderEnabled?Round(min*s.Border/100):0;
            int m=Round(min*margin/100),aw=canvas.Width-2*(m+b),ah=canvas.Height-2*(m+b);
            double scale=Math.Min(aw/(double)source.Width,ah/(double)source.Height);
            int w=Math.Max(1,Math.Min(aw,Round(source.Width*scale))),h=Math.Max(1,Math.Min(ah,Round(source.Height*scale)));
            return new FrameRect{X=(canvas.Width-w)/2,Y=(canvas.Height-h)/2,Width=w,Height=h,Border=b};
        }
        public static Bitmap Load(string path,int bound) {Size original;return Load(path,bound,out original);}
        public static Bitmap Load(string path,int bound,out Size original) {
            original=Size.Empty;
            // WIC supports the Windows-installed codecs and is used as a fallback for formats GDI+ cannot decode.
            Bitmap bitmap=null;
            try {
                using (var stream=new FileStream(path,FileMode.Open,FileAccess.Read,FileShare.ReadWrite))
                using (var input=Image.FromStream(stream,true,true)) {
                    int orientation=1;
                    try { orientation=BitConverter.ToUInt16(input.GetPropertyItem(0x112).Value,0); } catch(ArgumentException) {}
                    int sw=input.Width,sh=input.Height;original=orientation>=5&&orientation<=8?new Size(sh,sw):new Size(sw,sh);
                    double scale=Math.Min(1,bound/(double)Math.Max(sw,sh));
                    bitmap=new Bitmap(Math.Max(1,Round(sw*scale)),Math.Max(1,Round(sh*scale)),PixelFormat.Format32bppArgb);
                    using(var g=Graphics.FromImage(bitmap)) { Quality(g); g.Clear(Color.Transparent); g.DrawImage(input,new Rectangle(0,0,bitmap.Width,bitmap.Height),0,0,sw,sh,GraphicsUnit.Pixel); }
                    switch(orientation) {
                        case 2: bitmap.RotateFlip(RotateFlipType.RotateNoneFlipX);break;
                        case 3: bitmap.RotateFlip(RotateFlipType.Rotate180FlipNone);break;
                        case 4: bitmap.RotateFlip(RotateFlipType.Rotate180FlipX);break;
                        case 5: bitmap.RotateFlip(RotateFlipType.Rotate90FlipX);break;
                        case 6: bitmap.RotateFlip(RotateFlipType.Rotate90FlipNone);break;
                        case 7: bitmap.RotateFlip(RotateFlipType.Rotate270FlipX);break;
                        case 8: bitmap.RotateFlip(RotateFlipType.Rotate270FlipNone);break;
                    }
                    return bitmap;
                }
            } catch(OutOfMemoryException) { if(bitmap!=null) bitmap.Dispose(); }
              catch(ArgumentException) { if(bitmap!=null) bitmap.Dispose(); }
            using(var stream=File.OpenRead(path)) {
                var decoder=BitmapDecoder.Create(stream,BitmapCreateOptions.PreservePixelFormat,BitmapCacheOption.OnLoad);
                BitmapSource source=decoder.Frames[0];
                double scale=Math.Min(1,bound/(double)Math.Max(source.PixelWidth,source.PixelHeight));
                int orientation=1;
                var meta=source.Metadata as BitmapMetadata;
                if(meta!=null) { try { object value=meta.GetQuery("/app1/ifd/{ushort=274}"); if(value!=null) orientation=Convert.ToInt32(value); } catch {} }
                original=orientation>=5&&orientation<=8?new Size(source.PixelHeight,source.PixelWidth):new Size(source.PixelWidth,source.PixelHeight);
                if(scale<1) source=new TransformedBitmap(source,new System.Windows.Media.ScaleTransform(scale,scale));
                var converted=new FormatConvertedBitmap(source,System.Windows.Media.PixelFormats.Bgra32,null,0);
                bitmap=new Bitmap(converted.PixelWidth,converted.PixelHeight,PixelFormat.Format32bppArgb);
                var data=bitmap.LockBits(new Rectangle(0,0,bitmap.Width,bitmap.Height),ImageLockMode.WriteOnly,bitmap.PixelFormat);
                try { converted.CopyPixels(System.Windows.Int32Rect.Empty,data.Scan0,data.Stride*data.Height,data.Stride); } finally { bitmap.UnlockBits(data); }
                RotateFlipType[] flips={RotateFlipType.RotateNoneFlipNone,RotateFlipType.RotateNoneFlipNone,RotateFlipType.RotateNoneFlipX,RotateFlipType.Rotate180FlipNone,RotateFlipType.Rotate180FlipX,RotateFlipType.Rotate90FlipX,RotateFlipType.Rotate90FlipNone,RotateFlipType.Rotate270FlipX,RotateFlipType.Rotate270FlipNone};
                if(orientation>=2 && orientation<=8) bitmap.RotateFlip(flips[orientation]);
                return bitmap;
            }
        }
        public static void Quality(Graphics g) {
            g.CompositingMode=CompositingMode.SourceOver; g.CompositingQuality=CompositingQuality.HighQuality;
            g.InterpolationMode=InterpolationMode.HighQualityBicubic; g.PixelOffsetMode=PixelOffsetMode.HighQuality;
            g.SmoothingMode=SmoothingMode.AntiAlias;
        }
        public static Bitmap Render(Bitmap photo,Settings s,int edge) {return EditorRenderer.Render(photo,s,edge);}
        public static Bitmap Frost(Bitmap photo,Size target) {return Frost(photo,target,50);}
        public static Bitmap Frost(Bitmap photo,Size target,int amount) {
            double scale=Math.Min(1,(amount==0?1024.0:512.0)/Math.Max(target.Width,target.Height));
            int w=Math.Max(1,Round(target.Width*scale)),h=Math.Max(1,Round(target.Height*scale));
            var bitmap=new Bitmap(w,h,PixelFormat.Format32bppArgb);
            using(var g=Graphics.FromImage(bitmap)) {
                Quality(g);g.Clear(Color.White);
                double cover=Math.Max(w/(double)photo.Width,h/(double)photo.Height);
                int pw=Round(photo.Width*cover),ph=Round(photo.Height*cover);
                g.DrawImage(photo,new Rectangle((w-pw)/2,(h-ph)/2,pw,ph));
            }
            var rect=new Rectangle(0,0,w,h);var data=bitmap.LockBits(rect,ImageLockMode.ReadWrite,bitmap.PixelFormat);
            byte[] bytes=new byte[data.Stride*h];Marshal.Copy(data.Scan0,bytes,0,bytes.Length);
            if(amount>0)for(int pass=0;pass<3;pass++) {int radius=Math.Max(1,Round(amount*.35));bytes=Box(bytes,w,h,data.Stride,radius,true);bytes=Box(bytes,w,h,data.Stride,radius,false);}
            Marshal.Copy(bytes,0,data.Scan0,bytes.Length);bitmap.UnlockBits(data);return bitmap;
        }
        static byte[] Box(byte[] data,int w,int h,int stride,int radius,bool horizontal) {
            byte[] result=new byte[data.Length];
            int lines=horizontal?h:w,length=horizontal?w:h,step=horizontal?4:stride;
            for(int line=0;line<lines;line++) {
                int start=horizontal?line*stride:line*4;
                for(int channel=0;channel<3;channel++) {
                    int sum=0;for(int k=-radius;k<=radius;k++)sum+=data[start+Math.Max(0,Math.Min(length-1,k))*step+channel];
                    for(int p=0;p<length;p++) {
                        result[start+p*step+channel]=(byte)(sum/(2*radius+1));
                        sum+=data[start+Math.Min(length-1,p+radius+1)*step+channel]-data[start+Math.Max(0,p-radius)*step+channel];
                    }
                }
                for(int p=0;p<length;p++)result[start+p*step+3]=255;
            }
            return result;
        }
        static void DrawShadow(Graphics g,FrameRect f,Size canvas,Settings s) {
            RectangleF bounds;
            using(var bitmap=CreateShadow(f,canvas,s,out bounds))g.DrawImage(bitmap,bounds);
        }
        public static Bitmap CreateShadow(FrameRect f,Size canvas,Settings s,out RectangleF bounds) {
            double extent=Math.Min(canvas.Width,canvas.Height)*s.ShadowSize/100, sigma=Math.Max(.35,extent*.35),distance=extent*.7,rad=s.Angle*Math.PI/180;
            double l=f.X-f.Border+Math.Cos(rad)*distance,t=f.Y-f.Border+Math.Sin(rad)*distance,r=l+f.Width+2*f.Border,b=t+f.Height+2*f.Border;
            double bx=l-3*sigma,by=t-3*sigma,bw=r-l+6*sigma,bh=b-t+6*sigma;
            double scale=Math.Min(1,384/Math.Max(bw,bh));int w=Math.Max(1,(int)Math.Ceiling(bw*scale)),h=Math.Max(1,(int)Math.Ceiling(bh*scale));
            var bitmap=new Bitmap(w,h,PixelFormat.Format32bppArgb);var data=bitmap.LockBits(new Rectangle(0,0,w,h),ImageLockMode.WriteOnly,bitmap.PixelFormat);
            byte[] bytes=new byte[data.Stride*h];double[] xs=new double[w];
            for(int x=0;x<w;x++) {double p=bx+(x+.5)*bw/w;xs[x]=Cdf((p-l)/sigma)-Cdf((p-r)/sigma);}
            for(int y=0;y<h;y++) {double p=by+(y+.5)*bh/h,v=Cdf((p-t)/sigma)-Cdf((p-b)/sigma);for(int x=0;x<w;x++) bytes[y*data.Stride+x*4+3]=(byte)Math.Max(0,Math.Min(140,Round(140*xs[x]*v)));}
            Marshal.Copy(bytes,0,data.Scan0,bytes.Length);bitmap.UnlockBits(data);
            bounds=new RectangleF((float)bx,(float)by,(float)bw,(float)bh);return bitmap;
        }
        static double Cdf(double v) {double x=Math.Abs(v)/Math.Sqrt(2),t=1/(1+.3275911*x),erf=1-(((((1.061405429*t-1.453152027)*t)+1.421413741)*t-.284496736)*t+.254829592)*t*Math.Exp(-x*x);return .5*(1+(v<0?-erf:erf));}
        public static byte[] Jpeg(Bitmap image,int quality) {
            using(var stream=new MemoryStream()) { SaveJpeg(image,stream,quality);return stream.ToArray(); }
        }
        public static void SaveJpeg(Bitmap image,Stream stream,int quality) {
            var codec=ImageCodecInfo.GetImageEncoders().First(c=>c.FormatID==ImageFormat.Jpeg.Guid);
            using(var parameters=new EncoderParameters(1)) { parameters.Param[0]=new EncoderParameter(System.Drawing.Imaging.Encoder.Quality,(long)quality);image.Save(stream,codec,parameters); }
        }
        public static string Export(string source,Settings settings,string folder,int index,string batch) {
            settings=settings.Copy();settings.SourcePath=source;
            Directory.CreateDirectory(folder);
            string name=Path.GetFileNameWithoutExtension(source); foreach(char c in Path.GetInvalidFileNameChars()) name=name.Replace(c,'_');
            if(name.Length>70)name=name.Substring(0,70);
            string path=Path.Combine(folder,"FilmFrame_"+batch+"_"+index.ToString("0000")+"_"+name+".jpg");
            // CreateNew prevents overwriting any originals or previous exports, including parallel instances.
            Size original;
            using(var photo=Load(source,Math.Max(settings.LongEdge,2160),out original)) {
              settings.SourceWidth=original.Width;settings.SourceHeight=original.Height;
              using(var image=Render(photo,settings,settings.LongEdge)) {
                int suffix=0;string candidate=path;
                while(true) {
                    FileStream output;
                    try {output=new FileStream(candidate,FileMode.CreateNew,FileAccess.Write,FileShare.None);} catch(IOException) {if(!File.Exists(candidate))throw;candidate=Path.Combine(folder,Path.GetFileNameWithoutExtension(path)+"_"+(++suffix)+".jpg");continue;}
                    try {using(output) SaveJpeg(image,output,settings.Quality);return candidate;}
                    catch {output.Dispose();try{File.Delete(candidate);}catch{}throw;}
                }
            }
        }
        }
        public static BitmapSource ToSource(Bitmap image) {
            // BitmapSource.Create copies the pixel data; no intermediate PNG encode/decode.
            var data=image.LockBits(new Rectangle(0,0,image.Width,image.Height),ImageLockMode.ReadOnly,PixelFormat.Format32bppArgb);
            try {
                var source=BitmapSource.Create(image.Width,image.Height,96,96,System.Windows.Media.PixelFormats.Bgra32,null,data.Scan0,data.Stride*data.Height,data.Stride);source.Freeze();return source;
            } finally {image.UnlockBits(data);}
        }
        public static string SizeText(long bytes) {
            return bytes<1024?bytes+" B":bytes<1048576?(bytes/1024.0).ToString("0.0")+" KB":(bytes/1048576.0).ToString("0.00")+" MB";
        }
    }
}
