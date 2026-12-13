using System;
using System.IO;
using System.Reflection;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using Bitmap = System.Drawing.Bitmap;
using Size = System.Drawing.Size;

namespace FilmFrame {
    internal static class CameraFrame {
        public const int Mode = 3, MatteBlack = 2, Frosted = 0, White = 1, Walnut = 3;
        public static readonly string[] Backgrounds = {"毛玻璃", "纯白", "哑光黑", "胡桃木"};

        internal sealed class Model {
            public readonly string Name, File;
            public readonly Int32Rect Crop;
            public readonly Rect Screen;
            public readonly int[] StrapHoles;

            public Model(string name, string file, Int32Rect crop, Rect screen, params int[] strapHoles) {
                Name = name;
                File = file;
                Crop = crop;
                Screen = new Rect(screen.X - crop.X, screen.Y - crop.Y, screen.Width, screen.Height);
                StrapHoles = strapHoles;
            }
        }

        // Coordinates are in the original manufacturer photographs used by Android 1.11.1.
        public static readonly Model[] Models = {
            new Model("Sony α7R IV A", "a7.jpg", new Int32Rect(292,658,2416,1684), new Rect(697,1383,1051,789), 345,1125,26,2654,1107,26),
            new Model("Sony RX100 VI", "rx.jpg", new Int32Rect(326,384,2334,1344), new Rect(632,571,1380,1040)),
            new Model("Nikon Z6III", "nikon-z6iii.jpg", new Int32Rect(348,156,1370,960), new Rect(546,592,636,428), 377,423,12,1687,416,12),
            new Model("Nikon Z 8", "nikon-z8.jpg", new Int32Rect(340,62,1386,1074), new Rect(541,590,599,399), 370,369,13,1695,365,13),
            new Model("Nikon Z 30", "nikon-z30.jpg", new Int32Rect(384,354,1358,774), new Rect(563,620,642,429)),
            new Model("LUMIX S5II", "lumix-s5ii.jpg", new Int32Rect(0,316,2450,1846), new Rect(401,1294,1142,765))
        };

        internal sealed class Body {
            public readonly Model Model;
            public readonly BitmapSource Image, Shadow;
            public readonly Rect ShadowBounds;

            public Body(Model model, int sample) {
                Model = model;
                Image = Cutout(model, sample);
                int width = 480, height = Rounded(width * model.Crop.Height / (double)model.Crop.Width);
                const int blur = 15, pad = blur * 3;
                int paddedWidth = width + 2 * pad, paddedHeight = height + 2 * pad;
                var visual = new DrawingVisual();
                using (var dc = visual.RenderOpen()) dc.DrawImage(Image, new Rect(pad,pad,width,height));
                var mask = new RenderTargetBitmap(paddedWidth,paddedHeight,96,96,PixelFormats.Pbgra32);
                mask.Render(visual);
                var pixels = new byte[paddedWidth*paddedHeight*4];
                mask.CopyPixels(pixels,paddedWidth*4,0);
                var alpha = new byte[paddedWidth*paddedHeight];
                for (int i = 0; i < alpha.Length; i++) alpha[i] = pixels[4*i+3];
                for (int pass = 0; pass < 3; pass++) {
                    alpha = EditorRenderer.BlurMask(alpha,paddedWidth,paddedHeight,blur,true);
                    alpha = EditorRenderer.BlurMask(alpha,paddedWidth,paddedHeight,blur,false);
                }
                Array.Clear(pixels,0,pixels.Length);
                for (int i = 0; i < alpha.Length; i++) pixels[4*i+3] = alpha[i];
                Shadow = BitmapSource.Create(paddedWidth,paddedHeight,96,96,PixelFormats.Pbgra32,null,pixels,paddedWidth*4);
                Shadow.Freeze();
                double extra = pad * model.Crop.Width / (double)width;
                ShadowBounds = new Rect(-extra,-extra,model.Crop.Width+2*extra,model.Crop.Height+2*extra);
            }
        }

        internal sealed class Materials {
            public readonly Body Body;
            public readonly BitmapSource Wood;
            public Materials(Body body, BitmapSource wood) { Body = body; Wood = wood; }
        }

        static readonly object materialGate = new object();
        static readonly Body[] previewBodies = new Body[Models.Length];
        static Body fullBody;
        static BitmapSource previewWood, fullWood;

        public static Materials Load(Settings settings, bool preview, int edge) {
            lock (materialGate) {
                int index = settings.BodyModel;
                Body body;
                if (preview || edge <= 1080) {
                    body = previewBodies[index] ?? (previewBodies[index] = new Body(Models[index],2));
                } else {
                    if (fullBody == null || fullBody.Model != Models[index]) fullBody = new Body(Models[index],1);
                    body = fullBody;
                }
                BitmapSource wood = null;
                if (preview) wood = previewWood ?? (previewWood = Asset("walnut.png",1024));
                else if (settings.BodyBackground == Walnut) wood = fullWood ?? (fullWood = Asset("walnut.png",0));
                return new Materials(body,wood);
            }
        }

        static BitmapSource Asset(string file, int width) {
            using (var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("FilmFrame.Assets.Camera."+file)) {
                if (stream == null) throw new IOException("无法读取相机素材 "+file);
                var bitmap = new BitmapImage();
                bitmap.BeginInit();
                bitmap.CacheOption = BitmapCacheOption.OnLoad;
                bitmap.StreamSource = stream;
                if (width > 0) bitmap.DecodePixelWidth = width;
                bitmap.EndInit();
                bitmap.Freeze();
                return bitmap;
            }
        }

        static int Gray(byte[] pixels, int at) {
            return (pixels[at] + pixels[at+1] + pixels[at+2]) / 3;
        }

        static void ClearEdge(byte[] pixels, int at, int step, int width) {
            for (int x = 0; x < width; x++, at += step) {
                if (pixels[at+3] == 0) continue;
                if (Gray(pixels,at) < 212) break;
                pixels[at+3] = 0;
            }
        }

        static BitmapSource Cutout(Model model, int sample) {
            var cropped = new CroppedBitmap(Asset(model.File,0),model.Crop);
            BitmapSource source = sample == 1 ? (BitmapSource)cropped :
                new TransformedBitmap(cropped,new ScaleTransform(1.0/sample,1.0/sample));
            var converted = new FormatConvertedBitmap(source,PixelFormats.Bgra32,null,0);
            int w = source.PixelWidth, h = source.PixelHeight, stride = w*4;
            var pixels = new byte[stride*h];
            converted.CopyPixels(pixels,stride,0);
            var first = new int[w];
            var last = new int[w];
            for (int x = 0; x < w; x++) first[x] = h;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (Gray(pixels,y*stride+4*x) >= 213) continue;
                    first[x] = Math.Min(first[x],y);
                    last[x] = y;
                }
            }
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int at = y*stride+4*x;
                    if (y < first[x] || y > last[x]) pixels[at+3] = 0;
                    else {
                        double px = model.Crop.X+(x+.5)*sample, py = model.Crop.Y+(y+.5)*sample;
                        for (int hole = 0; hole < model.StrapHoles.Length; hole += 3) {
                            double dx = px-model.StrapHoles[hole], dy = py-model.StrapHoles[hole+1];
                            int radius = model.StrapHoles[hole+2];
                            if (dx*dx+dy*dy < radius*radius) pixels[at+3] = 0;
                        }
                    }
                }
                ClearEdge(pixels,y*stride,4,w);
                ClearEdge(pixels,y*stride+4*(w-1),-4,w);
            }
            var result = BitmapSource.Create(w,h,96,96,PixelFormats.Bgra32,null,pixels,stride);
            result.Freeze();
            return result;
        }

        static int Rounded(double value) { return Math.Max(1,(int)Math.Floor(value+.5)); }

        public static EditLayout Layout(Size photo, int edge) {
            bool portrait = photo.Height > photo.Width;
            double ratio = Math.Min(photo.Width,photo.Height)/(double)Math.Max(photo.Width,photo.Height);
            double total = 2.0/3 + ratio;
            int photoEdge = Math.Min(edge,Rounded(edge/total));
            int extent = Math.Max(2,photoEdge == edge ? Rounded(edge*total) : edge);
            int divider = Math.Min(extent-1,Rounded(photoEdge*2.0/3));
            var canvas = portrait ? new Size(extent,photoEdge) : new Size(photoEdge,extent);
            var frame = portrait ?
                new FrameRect {X=divider,Width=extent-divider,Height=photoEdge} :
                new FrameRect {Y=divider,Width=photoEdge,Height=extent-divider};
            return new EditLayout {Canvas=canvas,Frame=frame};
        }

        public static BitmapSource Backdrop(Bitmap photo, bool portrait) {
            using (var frost = Renderer.Frost(photo,portrait?new Size(341,512):new Size(512,341),95))
                return Renderer.ToSource(frost);
        }

        static void DrawBackground(DrawingContext dc, Rect area, Settings settings, BitmapSource frost, BitmapSource wood) {
            int finish = settings.BodyBackground;
            var fill = finish == White ? Brushes.White :
                new SolidColorBrush(finish == Frosted ? Color.FromRgb(52,59,56) : Color.FromRgb(16,16,18));
            dc.DrawRectangle(fill,null,area);
            var texture = finish == Walnut ? wood : finish == Frosted ? frost : null;
            if (texture != null) dc.DrawImage(texture,area);
            if (finish == White || settings.BodyLight == 0) return;
            byte light = (byte)(settings.BodyLight * 11 / 10);
            var tint = finish == Walnut ? Color.FromArgb(light,255,211,166) : Color.FromArgb(light,246,245,241);
            var glow = new RadialGradientBrush(tint,Color.FromArgb(0,tint.R,tint.G,tint.B)) {
                MappingMode=BrushMappingMode.Absolute,Center=new Point(area.Width*.02,area.Height*.02),
                GradientOrigin=new Point(area.Width*.02,area.Height*.02),RadiusX=area.Width*.84,RadiusY=area.Width*.84
            };
            dc.DrawRectangle(glow,null,area);
            dc.DrawRectangle(new LinearGradientBrush(Color.FromArgb(0,0,0,0),Color.FromArgb((byte)settings.BodyLight,0,0,0),new Point(0,0),new Point(1,1)),null,area);
        }

        internal static Matrix Placement(Model model, Rect area, bool portrait, Settings settings, out double bodyWidth) {
            double edge = portrait ? area.Height : area.Width;
            double divider = portrait ? area.Width : area.Height;
            double scale = Math.Min(edge*settings.BodySize/100/model.Crop.Width,divider*.92/model.Crop.Height);
            bodyWidth = model.Crop.Width*scale;
            double bodyHeight = model.Crop.Height*scale;
            double x = (area.Width-(portrait?bodyHeight:bodyWidth))/2;
            double y = (area.Height-(portrait?bodyWidth:bodyHeight))*settings.BodyY/100;
            var matrix = Matrix.Identity;
            matrix.Scale(scale,scale);
            if (portrait) matrix.Rotate(-90);
            matrix.Translate(x,portrait?y+bodyWidth:y);
            return matrix;
        }

        public static void Draw(DrawingContext dc, BitmapSource photo, Settings settings, EditLayout layout, BitmapSource frost, Materials materials) {
            var frame = layout.Frame;
            bool portrait = frame.X > 0;
            var area = new Rect(0,0,portrait?frame.X:layout.Canvas.Width,portrait?layout.Canvas.Height:frame.Y);
            dc.PushClip(new RectangleGeometry(area));
            DrawBackground(dc,area,settings,frost,materials == null ? null : materials.Wood);
            if (materials != null && materials.Body.Model == Models[settings.BodyModel]) {
                var body = materials.Body;
                var model = body.Model;
                double bodyWidth;
                var placement = Placement(model,area,portrait,settings,out bodyWidth);
                if (settings.BodyShade > 0) {
                    var shifted = placement;
                    shifted.Translate(bodyWidth*.018,bodyWidth*.035);
                    dc.PushTransform(new MatrixTransform(shifted));
                    dc.PushOpacity(settings.BodyShade/100);
                    dc.DrawImage(body.Shadow,body.ShadowBounds);
                    dc.Pop();
                    dc.Pop();
                }
                var transform = new MatrixTransform(placement);
                dc.PushTransform(transform);
                dc.DrawImage(body.Image,new Rect(0,0,model.Crop.Width,model.Crop.Height));
                dc.Pop();
                DrawScreen(dc,photo,transform.TransformBounds(model.Screen));
            }
            dc.Pop();

            var original = new Rect(frame.X,frame.Y,frame.Width,frame.Height);
            dc.DrawRectangle(Brushes.White,null,original);
            dc.DrawImage(photo,original);
        }

        static void DrawScreen(DrawingContext dc, BitmapSource photo, Rect screen) {
            double scale = Math.Max(screen.Width/photo.PixelWidth,screen.Height/photo.PixelHeight);
            double width = photo.PixelWidth*scale, height = photo.PixelHeight*scale;
            dc.PushClip(new RectangleGeometry(screen));
            dc.DrawRectangle(new SolidColorBrush(Color.FromRgb(8,9,10)),null,screen);
            dc.DrawImage(photo,new Rect(screen.X+(screen.Width-width)/2,screen.Y+(screen.Height-height)/2,width,height));
            dc.DrawRectangle(new LinearGradientBrush(Color.FromArgb(43,255,255,255),Color.FromArgb(0,255,255,255),new Point(0,0),new Point(1,1)),null,screen);
            dc.Pop();
        }
    }
}
