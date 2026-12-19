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
        public const int Mode = 3, MatteBlack = 2, Frosted = 0, White = 1, Walnut = 3, Cream = 4;
        public static readonly string[] Backgrounds = {"毛玻璃", "纯白", "哑光黑", "胡桃木", "米白色"};

        internal static int Detect(CameraData data){
            if(data==null)return -1;
            string make=(data.Make??"").ToUpperInvariant();
            string model=System.Text.RegularExpressions.Regex.Replace((data.Model??"").ToUpperInvariant().Replace('Α','A').Replace("Ⅲ","III").Replace("Ⅱ","II").Replace("Ⅳ","IV").Replace("Ⅴ","V").Replace("Ⅵ","VI"),"[^A-Z0-9]","");
            if(make.Length==0||make.Contains("SONY")){
                switch(System.Text.RegularExpressions.Regex.Replace(model,"^(SONY)","")){
                    case "ILCE7RM4A": case "ILCE7RM4": case "A7RIV": case "A7RIVA": case "A7R4": case "A7R4A": return 0;
                    case "DSCRX100M6": case "RX100VI": case "RX100M6": return 1;
                    case "ILCE7CM2": case "A7CII": case "A7C2": case "A7CM2": return 6;
                    case "ILCE7C": case "A7C": return 8;
                    case "ILCE7RM3A": case "ILCE7RM3": case "A7RIII": case "A7RIIIA": case "A7R3": return 10;
                    case "ILCE7RM5": case "A7RV": case "A7R5": return 11;
                    case "ILCE7RM6": case "A7RVI": case "A7R6": return 12;
                    case "ILCE7M4": case "A7M4": case "A7IV": return 17;
                    case "ILCE7M5": case "A7M5": case "A7V": return 18;
                }
            }
            if(make.Length==0||make.Contains("NIKON")){
                switch(System.Text.RegularExpressions.Regex.Replace(model,"^(NIKON)","")){
                    case "Z6III": case "Z63": return 2;
                    case "Z8": return 3;
                    case "Z30": return 4;
                    case "Z7II": case "Z72": return 13;
                    case "Z5II": case "Z52": return 14;
                    case "Z50II": case "Z502": return 19;
                }
            }
            if(make.Length==0||make.Contains("PANASONIC")||make.Contains("LUMIX")){
                switch(System.Text.RegularExpressions.Regex.Replace(model,"^(PANASONIC|LUMIX)","")){
                    case "DCS5M2": case "S5M2": case "S5II": return 5;
                }
            }
            if(make.Length==0||make.Contains("RICOH")){
                switch(System.Text.RegularExpressions.Regex.Replace(model,"^(RICOH)","")){
                    case "GRIII": case "GR3": return 15;
                    case "GRIV": case "GR4": return 16;
                }
            }
            if(make.Length==0||make.Contains("CANON")){
                switch(System.Text.RegularExpressions.Regex.Replace(model,"^(CANON)","")){
                    case "EOS90D": case "90D": return 20;
                }
            }
            return -1;
        }
        internal sealed class Model {
            public readonly string Name, File;
            public readonly Int32Rect Crop;
            public readonly Rect Screen;

            public Model(string name, string file, Int32Rect crop, Rect screen) {
                Name = name;
                File = file;
                Crop = crop;
                Screen = new Rect(screen.X - crop.X, screen.Y - crop.Y, screen.Width, screen.Height);
            }
        }

        // Coordinates are in the original manufacturer photographs used by Android 1.11.2.
        public static readonly Model[] Models = {
            new Model("Sony α7R IV", "a7.png", new Int32Rect(292,658,2416,1684), new Rect(697,1383,1051,789)),
            new Model("Sony RX100 VI", "rx.png", new Int32Rect(326,384,2334,1344), new Rect(632,571,1380,1040)),
            new Model("Nikon Z6III", "nikon-z6iii.png", new Int32Rect(348,156,1370,960), new Rect(546,592,636,428)),
            new Model("Nikon Z8", "nikon-z8.png", new Int32Rect(340,62,1386,1074), new Rect(541,590,599,399)),
            new Model("Nikon Z30", "nikon-z30.png", new Int32Rect(384,354,1358,774), new Rect(563,620,642,429)),
            new Model("LUMIX S5M2", "lumix-s5ii.png", new Int32Rect(0,316,2450,1846), new Rect(401,1294,1142,765)),
            new Model("Sony α7C II 黑色", "a7cii-b.png", new Int32Rect(60,216,680,368), new Rect(176,342,318,214)),
            new Model("Sony α7C II 银色", "a7cii-s.png", new Int32Rect(60,216,680,368), new Rect(176,342,318,214)),
            new Model("Sony α7C 黑色", "a7c-b.png", new Int32Rect(64,102,498,264), new Rect(151,179,224,168)),
            new Model("Sony α7C 银色", "a7c.png", new Int32Rect(64,102,498,264), new Rect(151,179,224,168)),
            new Model("Sony α7R III", "a7riii.png", new Int32Rect(56,56,512,358), new Rect(140,213,226,170)),
            new Model("Sony α7R V", "a7rv.png", new Int32Rect(50,54,526,362), new Rect(120,207,252,169)),
            new Model("Sony α7R VI", "a7rvi.png", new Int32Rect(48,54,530,362), new Rect(119,207,252,169)),
            new Model("Nikon Z7II", "nikon-z7ii.png", new Int32Rect(348,126,1376,990), new Rect(534,588,651,434)),
            new Model("Nikon Z5II", "nikon-z5ii.png", new Int32Rect(340,126,1384,994), new Rect(543,588,667,447)),
            new Model("RICOH GR III", "gr-iii.png", new Int32Rect(13,9,568,332), new Rect(47,84,339,226)),
            new Model("RICOH GR IV", "gr-iv.png", new Int32Rect(72,64,334,188), new Rect(88,101,197,132)),
            new Model("Sony α7M4","a7m4.png",new Int32Rect(42,54,534,366),new Rect(131,220,237,159)),
            new Model("Sony α7M5","a7m5.png",new Int32Rect(45,50,538,370),new Rect(121,205,256,171)),
            new Model("Nikon Z50II","nikon-z50ii.png",new Int32Rect(314,116,1426,1006),new Rect(539,570,694,469)),
            new Model("Canon EOS 90D","canon-90d.png",new Int32Rect(287,300,2486,1854),new Rect(670,1185,1120,758))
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
                if(index<0)body=null;
                else if (preview || edge <= 1080) {
                    body = previewBodies[index] ?? (previewBodies[index] = new Body(Models[index],Models[index].Crop.Width<900?1:2));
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

        // Use the same pre-masked body for preview and export.
        static BitmapSource Cutout(Model model,int sample) {
            return Asset(model.File,sample==1?0:model.Crop.Width/sample);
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
            var fill = finish == Cream ? new SolidColorBrush(Color.FromRgb(245,240,229)) : finish == White ? Brushes.White :
                new SolidColorBrush(finish == Frosted ? Color.FromRgb(52,59,56) : Color.FromRgb(16,16,18));
            dc.DrawRectangle(fill,null,area);
            var texture = finish == Walnut ? wood : finish == Frosted ? frost : null;
            if (texture != null) dc.DrawImage(texture,area);
            if (finish == White || finish == Cream || settings.BodyLight == 0) return;
            byte light = (byte)(settings.BodyLight * 11 / 10);
            var tint = finish == Walnut ? Color.FromArgb(light,255,211,166) : Color.FromArgb(light,246,245,241);
            var glow = new RadialGradientBrush(tint,Color.FromArgb(0,tint.R,tint.G,tint.B)) {
                MappingMode=BrushMappingMode.Absolute,Center=new Point(area.Width*.02,area.Height*.02),
                GradientOrigin=new Point(area.Width*.02,area.Height*.02),RadiusX=area.Width*.84,RadiusY=area.Width*.84
            };
            dc.DrawRectangle(glow,null,area);
            dc.DrawRectangle(new LinearGradientBrush(Color.FromArgb(0,0,0,0),Color.FromArgb((byte)settings.BodyLight,0,0,0),new Point(0,0),new Point(1,1)),null,area);
        }

        internal static int[] Limits(Settings s,bool portrait){
            if(s.BodyModel<0||s.ShowParams&&s.InfoCard)return new[]{150,100};
            var crop=Models[s.BodyModel].Crop;
            double ratio=(double)crop.Height/crop.Width;
            double width=Math.Min(s.BodySize/100,(2.0/3)*.92/ratio);
            double free=(portrait?1:2.0/3)-(portrait?width:width*ratio);
            int maxFont=Math.Min(150,(int)Math.Floor((free/2-.008)/.000558));
            double gap=Math.Max(.007+maxFont*.000558,free*Math.Min(s.BodyY,100-s.BodyY)/100);
            return new[]{maxFont,Math.Max(0,(int)Math.Floor(1000*(gap-.006-.000558*Math.Min(s.ParamSize,maxFont))))};
        }
        internal static Matrix Placement(Model model, Rect area, bool portrait, Settings settings, out double bodyWidth) {
            double edge = portrait ? area.Height : area.Width;
            double divider = portrait ? area.Width : area.Height;
            bool card=settings.ShowParams&&settings.InfoCard;
            double scale = Math.Min(edge*(card?Math.Min(65,settings.BodySize):settings.BodySize)/100/model.Crop.Width,divider*.92/model.Crop.Height);
            bodyWidth = model.Crop.Width*scale;
            double bodyHeight = model.Crop.Height*scale;
            double x = (area.Width-(portrait?bodyHeight:bodyWidth))/2;
            double free=area.Height-(portrait?bodyWidth:bodyHeight);
            double safe=settings.ShowParams?edge*(.007+Limits(settings,portrait)[0]*.000558):0;
            double y=Math.Max(safe,Math.Min(free-safe,free*settings.BodyY/100));
            if(card){
                double gap=CardGap(settings);
                if(portrait)y=Math.Max(0,free-edge*(.26+gap))*settings.BodyY/100;
                else{x=edge*.025;y=free*settings.BodyY/100;}
            }
            var matrix = Matrix.Identity;
            matrix.Scale(scale,scale);
            if (portrait) matrix.Rotate(-90);
            matrix.Translate(x,portrait?y+bodyWidth:y);
            return matrix;
        }

        public static void Draw(DrawingContext dc, BitmapSource photo, Settings settings, EditLayout layout, BitmapSource frost, Materials materials, CameraData metadata) {
            var frame = layout.Frame;
            bool portrait = frame.X > 0;
            var area = new Rect(0,0,portrait?frame.X:layout.Canvas.Width,portrait?layout.Canvas.Height:frame.Y);
            dc.PushClip(new RectangleGeometry(area));
            DrawBackground(dc,area,settings,frost,materials == null ? null : materials.Wood);
            if (settings.BodyModel>=0 && materials != null && materials.Body!=null && materials.Body.Model == Models[settings.BodyModel]) {
                var body = materials.Body;
                var model = body.Model;
                double bodyWidth;
                var placement=Placement(model,area,portrait,settings,out bodyWidth);
                if(settings.ShowParams&&settings.InfoCard){
                    DrawCard(dc,settings,metadata??new CameraData(),model,area,portrait,placement,bodyWidth);
                }else if(settings.ShowParams){
                    var limits=Limits(settings,portrait);
                    double edge=portrait?area.Height:area.Width;
                    double font=edge*.036*Math.Min(settings.ParamSize,limits[0])/100;
                    double pad=edge*Math.Min(settings.ParamInset,limits[1])/1000;
                    string parameters=Parameters(settings,metadata);
                    DrawLabel(dc,model.Name.Replace(" 黑色","").Replace(" 银色",""),area.Width,pad+font*.78,font,settings.BodyBackground);
                    if(parameters.Length>0)DrawLabel(dc,parameters,area.Width,area.Height-pad-font*.60,font*.77,settings.BodyBackground);
                }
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

        static double CardGap(Settings s){return .025+.00045*Math.Min(100,s.ParamInset);}
        static void DrawCard(DrawingContext dc,Settings s,CameraData meta,Model model,Rect area,bool portrait,Matrix placement,double width){
            double edge=portrait?area.Height:area.Width,gap=CardGap(s);
            double w=portrait?edge*.49:edge*(.94-gap)-width;
            double cx=portrait?area.Width/2:placement.OffsetX+width+gap*edge+w*.55;
            double cy=portrait?placement.OffsetY+edge*(gap+.126):area.Height/2;
            string name=model.Name.Replace(" 黑色","").Replace(" 银色","");
            int split=name.IndexOf(' ');
            string exposure=Parameters(s,meta).Replace(" · ","   ").Replace("ISO ","ISO").Replace("f/","F").Replace(" s","");
            string focal=System.Text.RegularExpressions.Regex.Replace((string.IsNullOrWhiteSpace(s.Focal)?meta.Focal:s.Focal).Trim(),@"(?i) *mm$","").Trim();
            if(focal.Length>0)exposure=(focal+"mm   "+exposure).Trim();
            string[] lines={name.Substring(0,split).ToUpperInvariant(),name.Substring(split+1),string.IsNullOrWhiteSpace(s.Lens)?meta.Lens:s.Lens.Trim(),exposure,s.Place.Trim()};
            double[] sizes={.72,1.24,.75,.84,.71};
            double total=0;
            for(int i=0;i<5;i++)if(lines[i].Length>0)total+=sizes[i]+.46;
            double font=Math.Min(edge*.00031*s.ParamSize,edge*(portrait?.205:.41)/total);
            Brush ink=s.BodyBackground==White||s.BodyBackground==Cream?new SolidColorBrush(Color.FromRgb(53,58,54)):Brushes.White;
            dc.PushOpacity(.43);var pen=new Pen(ink,Math.Max(1,edge*.001));
            if(portrait)dc.DrawLine(pen,new Point(cx-w*.32,cy-edge*.126),new Point(cx+w*.32,cy-edge*.126));
            else dc.DrawLine(pen,new Point(cx-w*.55,cy-edge*.18),new Point(cx-w*.55,cy+edge*.18));
            dc.Pop();
            double y=cy-total*font/2;
            for(int i=0;i<5;i++){
                if(lines[i].Length==0)continue;
                bool strong=i==1||i==3;
                var line=new FormattedText(lines[i],System.Globalization.CultureInfo.InvariantCulture,FlowDirection.LeftToRight,
                    new Typeface(Program.Font,FontStyles.Normal,strong?FontWeights.Bold:FontWeights.Normal,FontStretches.Normal),font*sizes[i],ink,1.0);
                double scale=Math.Min(1,w*.94/Math.Max(1,line.Width)),h=font*(sizes[i]+.46);
                dc.PushTransform(new TranslateTransform(cx,y+h/2));dc.PushTransform(new ScaleTransform(scale,scale));dc.PushOpacity(strong?1:.87);
                var pos=new Point(-line.Width/2,-line.Height/2);
                if(s.BodyBackground==Frosted)dc.DrawGeometry(null,new Pen(new SolidColorBrush(Color.FromArgb(144,0,0,0)),font*.06),line.BuildGeometry(pos));
                dc.DrawText(line,pos);dc.Pop();dc.Pop();dc.Pop();y+=h;
            }
        }
        internal static string Parameters(Settings s,CameraData m){
            m=m??new CameraData();
            var parts=new System.Collections.Generic.List<string>();
            string[] manual={s.Aperture,s.Exposure,s.Iso},original={m.Aperture,m.Exposure,m.Iso};
            for(int i=0;i<3;i++){
                string raw=string.IsNullOrWhiteSpace(manual[i])?original[i]:manual[i];
                string value=System.Text.RegularExpressions.Regex.Replace((raw??"").Trim(),i==0?"(?i)^f/? *":i==1?"(?i) *s$":"(?i)^iso *","").Trim();
                if(value.Length>0)parts.Add(i==0?"f/"+value:i==1?value+" s":"ISO "+value);
            }
            return string.Join(" · ",parts);
        }
        static void DrawLabel(DrawingContext dc,string value,double width,double y,double size,int background){
            var ink=background==White||background==Cream?new SolidColorBrush(Color.FromRgb(66,69,66)):Brushes.White;
            var line=new FormattedText(value,System.Globalization.CultureInfo.InvariantCulture,FlowDirection.LeftToRight,
                new Typeface(Program.Font,FontStyles.Normal,FontWeights.SemiBold,FontStretches.Normal),size,ink,1.0);
            double s=Math.Min(1,width*.92/Math.Max(1,line.Width));
            dc.PushTransform(new TranslateTransform(width/2,y));dc.PushTransform(new ScaleTransform(s,s));
            var pos=new Point(-line.Width/2,-line.Height/2);
            if(background==Frosted)dc.DrawGeometry(null,new Pen(new SolidColorBrush(Color.FromArgb(144,0,0,0)),size*.09),line.BuildGeometry(pos));
            dc.DrawText(line,pos);dc.Pop();dc.Pop();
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
