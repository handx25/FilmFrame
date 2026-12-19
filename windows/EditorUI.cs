using System;
using System.IO;
using System.Linq;
using System.Collections.Generic;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Media.Imaging;
using Microsoft.Win32;

namespace FilmFrame {
    public partial class MainWindow {
        public int editorMode;
        public bool HomeVisible {get{return homeLayer!=null&&homeLayer.Visibility==Visibility.Visible;}}
        public ScrollViewer ThumbnailScroll,SettingsScroll;
        public string currentSection="frame";
        Grid settingsHost,homeLayer,photoWorkspace;
        StackPanel settingsNavigation;
        bool panelExpanded;
        internal int BatchLongEdge=2160, BatchQuality=90;
        TextBlock modeTitle;
        string lastFolder="";
        readonly List<Slider> allSliders=new List<Slider>();
        readonly List<Action> refreshers=new List<Action>();
        readonly List<Action> exportRefreshers=new List<Action>();
        readonly string[] modeNames={"简约边框","胶片边框","色卡边框","相机边框"};
        Dictionary<string,Slider> ranges=new Dictionary<string,Slider>();
        PresetStore presets;
        bool loadingStamp;
        public Settings StateFor(Photo photo){Settings s;if(!photo.Edits.TryGetValue(editorMode,out s)){s=Settings.Defaults(editorMode);if(editorMode==CameraFrame.Mode)s.BodyModel=CameraFrame.Detect(photo.Metadata);photo.Edits[editorMode]=s;}return s;}
        public void StoreCurrent(){if(Selected>=0&&Selected<Photos.Count){Values.SourcePath=Photos[Selected].Path;Values.SourceWidth=Photos[Selected].Width;Values.SourceHeight=Photos[Selected].Height;Photos[Selected].Edits[editorMode]=Values.Copy();}}
        void RestoreCurrent(){Values=Selected>=0&&Selected<Photos.Count?StateFor(Photos[Selected]).Copy():Settings.Defaults(editorMode);if(Selected>=0){Values.SourcePath=Photos[Selected].Path;Values.SourceWidth=Photos[Selected].Width;Values.SourceHeight=Photos[Selected].Height;}}
        public void EnterEditor(int mode){if(Busy||Importing||loadingStamp)return;preloadGeneration++;StoreCurrent();editorMode=mode;foreach(var photo in Photos)photo.Edits.Remove(mode);RestoreCurrent();panelExpanded=false;currentSection=mode==CameraFrame.Mode?"body":mode==2?"color":"frame";modeTitle.Text=modeNames[mode];homeLayer.Visibility=Visibility.Collapsed;editor.Visibility=Visibility.Visible;BuildSettingsPage(currentSection);revision++;UpdateControls();RebuildThumbnails();ScheduleRender();}
        public void ShowHome(){if(Busy||Importing||loadingStamp)return;preloadGeneration++;StoreCurrent();CancelEstimate();debounce.Stop();editor.Visibility=Visibility.Collapsed;homeLayer.Visibility=Visibility.Visible;}
        void BuildHome(){
            presets=new PresetStore(Program.DataFolder);homeLayer=new Grid{Background=Cream};Grid.SetRow(homeLayer,1);Root.Children.Add(homeLayer);
            var layout=new Grid{Width=1080,Height=620,Margin=new Thickness(30)};layout.RowDefinitions.Add(new RowDefinition{Height=new GridLength(98)});layout.RowDefinitions.Add(new RowDefinition{Height=new GridLength(1,GridUnitType.Star)});layout.RowDefinitions.Add(new RowDefinition{Height=new GridLength(42)});
            var heading=new StackPanel{Margin=new Thickness(8,8,0,0)};heading.Children.Add(Text("FilmFrame",30,Ink,true));layout.Children.Add(heading);
            var version=Text("v1.3.1_win",12,Muted,false);version.HorizontalAlignment=HorizontalAlignment.Right;version.VerticalAlignment=VerticalAlignment.Top;version.Margin=new Thickness(0,24,8,0);layout.Children.Add(version);
            const double gap=20, pad=24;
            double cardWidth=(layout.Width-2*gap)/2;
            double side=cardWidth/4;
            var cards=new UniformGrid{Columns=2,Rows=2,Height=2*(side+2*pad+gap),VerticalAlignment=VerticalAlignment.Center};
            Grid.SetRow(cards,1);layout.Children.Add(cards);
            for(int i=0;i<modeNames.Length;i++){
                int mode=i;
                var box=new DockPanel{Margin=new Thickness(pad,0,32,0)};
                var icon=new System.Windows.Controls.Image{Source=HomeSample(i),Width=side,Height=side};
                RenderOptions.SetBitmapScalingMode(icon,BitmapScalingMode.HighQuality);
                DockPanel.SetDock(icon,Dock.Left);box.Children.Add(icon);
                var arrow=Text("›",28,Green,true);arrow.Width=14;arrow.TextAlignment=TextAlignment.Center;
                DockPanel.SetDock(arrow,Dock.Right);box.Children.Add(arrow);
                var title=Text(modeNames[i],23,Ink,true);title.TextAlignment=TextAlignment.Center;box.Children.Add(title);
                var b=Pill(modeNames[i],delegate{EnterEditor(mode);},false,"home:"+i);
                b.Template=(ControlTemplate)System.Windows.Markup.XamlReader.Parse("<ControlTemplate xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' TargetType='Button'><Border Background='{TemplateBinding Background}' BorderBrush='#E5E8DF' BorderThickness='0.8' CornerRadius='26'><ContentPresenter/></Border></ControlTemplate>");
                b.Content=box;b.Background=Brushes.White;b.Padding=new Thickness(0);b.Margin=new Thickness(gap/2);cards.Children.Add(b);
            }
            var view=new Viewbox{Child=layout,Stretch=Stretch.Uniform};homeLayer.Children.Add(view);editor.Visibility=Visibility.Collapsed;
        }
        static readonly Geometry CameraIcon=Geometry.Parse("M 5,6 L 8,6 10,3 14,3 16,6 19,6 Q 22,6 22,9 L 22,17 Q 22,20 19,20 L 5,20 Q 2,20 2,17 L 2,9 Q 2,6 5,6 Z");
        static readonly Geometry BackgroundIcon=Geometry.Parse("M 2,7 L 12,2 22,7 12,12 Z M 2,12 L 12,17 22,12 M 2,17 L 12,22 22,17");

        static Geometry ActionGeometry(string key){
            string path;
            switch(key){
                case "params":path="M3,6H21 M3,12H21 M3,18H21 M8,3V9 M16,9V15 M10,15V21";break;
                case "add":path="M12,3 V21 M3,12 H21";break;
                case "clear":path="M3,6 H21 M9,3 H15 M6,6 L7,21 H17 L18,6 M10,10 V17 M14,10 V17";break;
                case "sync:all":path="M3,11 A9,9 0 0 1 19,6 L21,9 M21,4 V9 H16 M21,13 A9,9 0 0 1 5,18 L3,15 M3,20 V15 H8";break;
                case "back":path="M15,4 L7,12 15,20";break;
                case "frame":case "color":path="M2,2H22V22H2Z M6,6H18V18H6Z";break;
                case "canvas":path="M5,2H19V22H5Z M9,6H15 M9,18H15";break;
                case "watermark":path="M12,2 C10,6 4,11 4,15 A8,7 0 0 0 20,15 C20,11 14,6 12,2Z";break;
                case "ok":path="M3,12 L9,18 21,5";break;
                case "cancel":path="M5,5 L19,19 M5,19 L19,5";break;
                case "stop":path="M5,5H19V19H5Z";break;
                case "photo":path="M2,4H22V20H2Z M2,17L9,10 14,15 17,12 22,17";break;
                default:path="M12,15V2 M6,8L12,2 18,8 M3,14V21H21V14";break;
            }
            return Geometry.Parse(path);
        }
        FrameworkElement CameraNavContent(string key,string label,bool active){
            var ink=active?Brushes.White:Green;
            var pen=new Pen(ink,1.8){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round,LineJoin=PenLineJoin.Round};
            var drawing=new DrawingGroup();
            using(var dc=drawing.Open()){
                dc.DrawRectangle(Brushes.Transparent,null,new Rect(0,0,24,24));
                dc.DrawGeometry(null,pen,key=="body"?CameraIcon:key=="desk"?BackgroundIcon:ActionGeometry(key));
                if(key=="body")dc.DrawEllipse(null,pen,new Point(12,13),4,4);
            }
            var content=new StackPanel{Orientation=Orientation.Horizontal};
            content.Children.Add(new System.Windows.Controls.Image{Source=new DrawingImage(drawing),Width=20,Height=20,Margin=new Thickness(0,0,6,0)});
            content.Children.Add(Text(label,13,ink,true));
            return content;
        }

        static BitmapSource HomeSample(int mode){
            using(var stream=typeof(MainWindow).Assembly.GetManifestResourceStream("FilmFrame.Assets.home-"+mode+".png")){
                var image=new BitmapImage();
                image.BeginInit();
                image.CacheOption=BitmapCacheOption.OnLoad;
                image.StreamSource=stream;
                image.EndInit();image.Freeze();
                return image;
            }
        }
        internal void BuildSettingsPage(string section){
            string previousSection=currentSection;bool was=initializing;initializing=true;currentSection=section;settingsHost.Children.Clear();allSliders.Clear();ranges.Clear();refreshers.Clear();RatioButtons.Clear();CanvasButtons.Clear();BorderColorButtons.Clear();ClarityButtons.Clear();
            settingsNavigation.Children.Clear();
            string[] keys=editorMode==0?new[]{"frame","canvas","watermark"}:editorMode==1?new[]{"frame","watermark"}:editorMode==CameraFrame.Mode?new[]{"body","desk","params"}:new[]{"color"};
            foreach(var key in keys){
                string target=key;
                string label=key=="body"?"机身":key=="desk"?"背景":key=="params"?"参数":key=="canvas"?"画布":key=="watermark"?"水印":"画框";
                var button=Pill(label,delegate{
                    if(Busy||Importing||loadingStamp)return;
                    panelExpanded=!panelExpanded||currentSection!=target;
                    BuildSettingsPage(target);
                    Buttons["section:"+target].Focus();
                },panelExpanded&&key==section,"section:"+key);
                {
                    bool active=panelExpanded&&key==section;
                    button.Content=CameraNavContent(key,label,active);
                    System.Windows.Automation.AutomationProperties.SetName(button,label);
                    button.Padding=new Thickness(12,5,12,5);
                }
                button.Width=108;
                button.Margin=new Thickness(0,0,8,0);
                settingsNavigation.Children.Add(button);
            }
            settingsHost.Visibility=panelExpanded?Visibility.Visible:Visibility.Collapsed;
            Grid.SetColumnSpan(photoWorkspace,panelExpanded?1:3);
            var panel=new StackPanel();
            SettingsScroll=new ScrollViewer{Content=panel,VerticalScrollBarVisibility=ScrollBarVisibility.Auto,HorizontalScrollBarVisibility=ScrollBarVisibility.Disabled,Padding=new Thickness(0,0,8,0)};
            var card=Card(SettingsScroll);settingsHost.Children.Add(card);
            if(section=="frame")BuildFramePage(panel);else if(section=="canvas")BuildCanvasPage(panel);else if(section=="watermark")BuildWatermarkPage(panel);else if(section=="body")BuildCameraBodyPage(panel);else if(section=="desk")BuildCameraBackgroundPage(panel);else if(section=="params")BuildParams(panel);else BuildColorPage(panel);
            initializing=was;RefreshControls();
            if(!was&&panelExpanded){var translate=new TranslateTransform();card.RenderTransform=translate;int from=Array.IndexOf(keys,previousSection),to=Array.IndexOf(keys,section);translate.BeginAnimation(TranslateTransform.XProperty,new DoubleAnimation(from<=to?22:-22,0,TimeSpan.FromMilliseconds(200)){EasingFunction=new CubicEase{EasingMode=EasingMode.EaseOut}});card.BeginAnimation(OpacityProperty,new DoubleAnimation(0,1,TimeSpan.FromMilliseconds(160)));}
        }
        static void Space(StackPanel parent,double height){parent.Children.Add(new Border{Height=height});}
        void Heading(StackPanel panel,string title){panel.Children.Add(Text(title,17,Ink,true));Space(panel,16);}
        void Choices(StackPanel panel,string[] labels,string key,Func<int> selected,Action<int> change,int columns=0){
            var list=new List<Button>();var grid=new UniformGrid{Columns=columns==0?labels.Length:columns};for(int i=0;i<labels.Length;i++){int id=i;var b=Pill(labels[i],delegate{if(initializing||Busy||Importing||loadingStamp)return;change(id);Changed();},false,key+":"+(key=="watermark:mode"?i*2:i));StyleSegment(b);list.Add(b);grid.Children.Add(b);}
            panel.Children.Add(new Border{Background=Group,CornerRadius=new CornerRadius(10),Padding=new Thickness(3),Child=grid});refreshers.Add(delegate{SelectStyle(list,selected());});
        }
        ToggleButton Toggle(StackPanel panel,string title,string key,Func<bool> get,Action<bool> change){var toggle=SwitchHeader(panel,title,get(),delegate(bool value){if(initializing)return;change(value);Changed();},key);refreshers.Add(delegate{toggle.IsChecked=get();});return toggle;}
        StackPanel Range(StackPanel panel,string label,string key,double min,double max,Func<double> get,double factor,string suffix){
            Slider slider;TextBlock text;var body=NewSlider(label,min,max,get()/factor,factor,key,out slider,out text);body.Margin=new Thickness(0,0,0,12);panel.Children.Add(body);ranges[key]=slider;
            var minus=Buttons[key+":minus"];var plus=Buttons[key+":plus"];
            refreshers.Add(delegate{if(key=="margin"||key=="vertical")slider.Maximum=Math.Max(max,get()/factor);if(key=="body:size")slider.Maximum=Values.ShowParams&&Values.InfoCard?65:88;if(key=="body:inset"||key=="body:font"){
                    bool portrait=Selected>=0&&Selected<Photos.Count&&Photos[Selected].Height>Photos[Selected].Width;
                    slider.Maximum=CameraFrame.Limits(Values,portrait)[key=="body:font"?0:1];
                }
                slider.Value=Math.Min(slider.Maximum,get()/factor);text.Text=(key=="body:inset"&&Values.InfoCard?"信息间距":label)+"  "+(slider.Value*factor).ToString(factor<1?"0.0":"0")+suffix;minus.IsEnabled=slider.Value>slider.Minimum;plus.IsEnabled=slider.Value<slider.Maximum;});return body;
        }
        void ShowWhen(FrameworkElement element,Func<bool> visible){refreshers.Add(delegate{element.Visibility=visible()?Visibility.Visible:Visibility.Collapsed;});}
        TextBox Input(StackPanel panel,string value,string key,Action<string> change,string placeholder="",int limit=80){
            var input=new TextBox{Text=value??"",Height=40,Padding=new Thickness(12,0,12,0),VerticalContentAlignment=VerticalAlignment.Center,Background=Group,Foreground=Ink,BorderThickness=new Thickness(0),FontSize=13,MaxLength=limit,ToolTip=placeholder};
            input.Template=(ControlTemplate)System.Windows.Markup.XamlReader.Parse("<ControlTemplate xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' xmlns:x='http://schemas.microsoft.com/winfx/2006/xaml' TargetType='TextBox'><Border CornerRadius='8' Background='{TemplateBinding Background}' BorderBrush='#DAE1D8' BorderThickness='1' Padding='{TemplateBinding Padding}'><Grid><ScrollViewer x:Name='PART_ContentHost' VerticalAlignment='Center'/><TextBlock x:Name='hint' Text='{TemplateBinding ToolTip}' Foreground='#90978F' VerticalAlignment='Center' IsHitTestVisible='False' Visibility='Collapsed'/></Grid></Border><ControlTemplate.Triggers><Trigger Property='Text' Value=''><Setter TargetName='hint' Property='Visibility' Value='Visible'/></Trigger></ControlTemplate.Triggers></ControlTemplate>");
            input.TextChanged+=delegate{if(initializing||Busy||loadingStamp)return;change(input.Text);Changed();};System.Windows.Automation.AutomationProperties.SetName(input,key);input.Tag=key;panel.Children.Add(input);return input;
        }
        // Keep the same input and caret when changing photos. Programmatic changes
        // run inside RefreshControls, which suppresses edit callbacks.
        void PhotoInput(StackPanel panel,Func<string> value,string key,Action<string> change,int limit,Func<string> hint=null){
            var input=Input(panel,value(),key,change,hint==null?"":hint(),limit);
            refreshers.Add(delegate{
                string next=value()??"";
                if(input.Text!=next){input.Text=next;input.IsUndoEnabled=false;input.IsUndoEnabled=true;}
                if(hint!=null)input.ToolTip=hint()??"";
            });
        }
        void BuildFramePage(StackPanel panel){
            Heading(panel,"画框");
            if(editorMode==0){Toggle(panel,"横竖边框等宽","equal",()=>Values.EqualBorders,v=>{Values.EqualBorders=v;Values.RatioLocked=false;if(v)Values.VerticalMargin=Values.Margin;});Space(panel,12);}
            if(editorMode==1){
                Heading(panel,"画布比例");
                int[] ratios={0,1,4};
                Choices(panel,new[]{"1:1","3:4","9:16"},"filmRatio",()=>Array.IndexOf(ratios,Values.Ratio),i=>Values.Ratio=ratios[i]);
                Space(panel,14);
            }
            Range(panel,editorMode==0?"横向边框粗细":"最小留白","margin",0,editorMode==0?500:250,()=>Values.Margin,.1,"");
            if(editorMode==0){var vertical=Range(panel,"竖向边框粗细","vertical",0,500,()=>Values.VerticalMargin,.1,"");ShowWhen(vertical,()=>!Values.EqualBorders);}
            Range(panel,"照片圆角","corner",0,500,()=>Values.Corner,.1,"");
            if(editorMode==1){
            BorderSwitch=Toggle(panel,"添加边框","border-switch",()=>Values.BorderEnabled,v=>Values.BorderEnabled=v);Space(panel,10);
            var bd=new StackPanel();panel.Children.Add(bd);BorderDetails=bd;Range(bd,"边框粗细","border",0,50,()=>Values.Border,.1,"");ShowWhen(bd,()=>Values.BorderEnabled);Space(panel,16);
            }
            ShadowSwitch=Toggle(panel,"添加阴影","shadow-switch",()=>Values.ShadowEnabled,v=>Values.ShadowEnabled=v);Space(panel,10);
            var sd=new StackPanel();panel.Children.Add(sd);ShadowDetails=sd;Range(sd,"阴影大小","shadow",0,100,()=>Values.ShadowSize,.1,"");Range(sd,"阴影角度","angle",0,360,()=>Values.Angle,1,"°");ShowWhen(sd,()=>Values.ShadowEnabled);
        }
        void Swatches(StackPanel panel,string[] names,string key,Func<int> selected,Action<int> set){
            var grid=new UniformGrid{Columns=names.Length};panel.Children.Add(grid);
            for(int i=0;i<names.Length;i++){
                int index=i,material=names.Length==3?new[]{1,2,0}[i]:i;
                var b=Pill(names[i],delegate{set(index);Changed();},false,key+":"+index);
                var stack=new StackPanel();b.Content=stack;b.Padding=new Thickness(1,4,1,4);b.Height=80;
                var sample=new Border{Width=42,Height=42,CornerRadius=new CornerRadius(11),BorderThickness=new Thickness(1)};
                sample.Background=material==0?(Brush)new LinearGradientBrush(Color.FromRgb(236,226,194),Color.FromRgb(68,104,95),50):
                    material==3?(Brush)new LinearGradientBrush(Color.FromRgb(139,88,55),Color.FromRgb(52,27,12),65):
                    Brush(material==1?"#FFFFFF":material==2?"#151516":"#F5F0E5");
                stack.Children.Add(sample);var title=Text(names[i],12,Ink,false);title.HorizontalAlignment=HorizontalAlignment.Center;title.Margin=new Thickness(0,5,0,0);stack.Children.Add(title);
                refreshers.Add(delegate{bool on=index==selected();sample.BorderThickness=new Thickness(on?2:1);sample.BorderBrush=on?Brush("#246950"):Hair;title.Foreground=on?Brush("#246950"):Muted;b.Background=Brushes.Transparent;});
                grid.Children.Add(b);
            }
        }
        void BuildCanvasPage(StackPanel panel){
            Heading(panel,"画布比例");
            var picker=Pill("",null,false,"ratioPicker");picker.Height=42;panel.Children.Add(picker);
            refreshers.Add(delegate{picker.Content=(Values.RatioLocked?Renderer.Ratios[Values.Ratio]:"自由比例")+"    ⌄";});
            picker.Click+=delegate{
                var list=new StackPanel();
                var popup=new Popup{PlacementTarget=picker,Placement=PlacementMode.Bottom,AllowsTransparency=true,StaysOpen=false,
                    Child=new Border{Width=picker.ActualWidth,Background=Brushes.White,BorderBrush=Hair,BorderThickness=new Thickness(1),CornerRadius=new CornerRadius(14),Padding=new Thickness(5),Child=list}};
                for(int k=0;k<Renderer.Ratios.Length;k++){
                    int i=k;bool active=Values.RatioLocked&&Values.Ratio==i;
                    var option=Pill(Renderer.Ratios[i]+(active?"  ✓":""),delegate{
                        popup.IsOpen=false;Values.Ratio=i;Values.RatioLocked=true;Values.EqualBorders=false;
                        if(Selected>=0){var m=EditorRenderer.Margins(new System.Drawing.Size(Photos[Selected].Width,Photos[Selected].Height),Values);Values.Margin=Math.Round(m[0],1);Values.VerticalMargin=Math.Round(m[1],1);}
                        Changed();
                    },false,"ratio:"+i);
                    option.Background=active?Brush("#E1ECDF"):Brushes.White;option.Height=38;list.Children.Add(option);
                }
                popup.PreviewKeyDown+=delegate(object o,KeyEventArgs e){if(e.Key==Key.Escape)popup.IsOpen=false;};
                popup.IsOpen=true;
            };
            Space(panel,18);Heading(panel,"画布颜色");Swatches(panel,new[]{"白色","黑色","毛玻璃"},"canvas",()=>Values.Background,i=>Values.Background=i);Space(panel,14);
            var frost=Range(panel,"毛玻璃模糊度","frost",0,100,()=>Values.FrostBlur,1,"");ShowWhen(frost,()=>Values.Background==2);
        }
        void BuildWatermarkPage(StackPanel panel){
            Heading(panel,"水印");BuildPresetControls(panel,0);
            Choices(panel,new[]{"关闭","图片"},"watermark:mode",()=>Values.WatermarkMode==2?1:0,i=>Values.WatermarkMode=i*2);Space(panel,14);
            var details=new StackPanel();panel.Children.Add(details);ShowWhen(details,()=>Values.WatermarkMode==2);

            var import=Pill("导入图片",async delegate{await PickWatermark();},false,"watermark:image");import.Height=40;details.Children.Add(import);ShowWhen(import,()=>Values.WatermarkMode==2);refreshers.Add(delegate{import.Content=loadingStamp?"正在读取…":string.IsNullOrEmpty(Values.StampPath)?"导入图片":"更换图片";});Space(details,14);
            Range(details,"水印大小","watermark:size",10,70,()=>Values.WatermarkSize,1,"");Range(details,"不透明度","watermark:opacity",10,100,()=>Values.WatermarkOpacity,1,"");
            details.Children.Add(Text("位置",13,Ink,true));Space(details,8);
            if(editorMode==1){Choices(details,new[]{"左下","下中","右下"},"watermark:position",()=>Values.WatermarkPosition%3,i=>{Values.WatermarkPosition=6+i;Values.WatermarkX=i*50;Values.WatermarkY=100;});Space(details,14);Range(details,"边缘位置","watermark:margin",0,1000,()=>Values.WatermarkMargin,.1,"");}
            else {Choices(details,new[]{"左上","上中","右上","左中","居中","右中","左下","下中","右下"},"watermark:position",()=>Math.Abs(Values.WatermarkX-Values.WatermarkPosition%3*50)<.01&&Math.Abs(Values.WatermarkY-Values.WatermarkPosition/3*50)<.01?Values.WatermarkPosition:-1,i=>{Values.WatermarkPosition=i;Values.WatermarkX=i%3*50;Values.WatermarkY=i/3*50;},3);Space(details,14);Range(details,"水平位置","watermark:x",0,1000,()=>Values.WatermarkX,.1,"");Range(details,"垂直位置","watermark:y",0,1000,()=>Values.WatermarkY,.1,"");}
        }
        Button cameraChoice;
        void PositionChoice(){
            if(cameraChoice==null)return;
            bool visible=editorMode==CameraFrame.Mode&&Selected>=0&&Selected<Photos.Count&&Values.BodyModel<0;
            cameraChoice.Visibility=visible?Visibility.Visible:Visibility.Collapsed;
            if(!visible)return;
            var photo=Photos[Selected];
            var layout=CameraFrame.Layout(new System.Drawing.Size(photo.Width,photo.Height),Values.LongEdge);
            var size=layout.Canvas;
            double scale=Math.Min(PreviewImage.ActualWidth/size.Width,PreviewImage.ActualHeight/size.Height);
            double width=layout.Frame.X>0?layout.Frame.X:size.Width;
            double height=layout.Frame.Y>0?layout.Frame.Y:size.Height;
            var transforms=new TransformGroup();
            double factor=Math.Min(1,Math.Min(width*scale/140,height*scale/54));
            transforms.Children.Add(new ScaleTransform(factor,factor));
            transforms.Children.Add(new TranslateTransform((width-size.Width)*scale/2,(height-size.Height)*scale/2));
            cameraChoice.RenderTransformOrigin=new Point(.5,.5);
            cameraChoice.RenderTransform=transforms;
        }
        void ChooseCamera(){
            if(Busy||Importing||loadingStamp||editorMode!=CameraFrame.Mode)return;
            if(!panelExpanded||currentSection!="body"){panelExpanded=true;BuildSettingsPage("body");}
            SettingsScroll.ScrollToTop();Root.UpdateLayout();
            OpenModels(Buttons["body:model"]);
        }
        void BuildCameraBodyPage(StackPanel panel){
            panel.Children.Add(Text("相机型号",14,Ink,true));
            Space(panel,8);
            var picker=Pill("",null,false,"body:model");
            picker.Height=42;picker.Tag="body:model";
            var title=Text("",14,Ink,false);var head=new DockPanel{LastChildFill=true};
            var arrow=Text("⌄",18,Green,true);DockPanel.SetDock(arrow,Dock.Right);head.Children.Add(arrow);head.Children.Add(title);
            picker.Content=head;
            picker.Click+=delegate{OpenModels(picker);};
            panel.Children.Add(picker);
            refreshers.Add(delegate{
                title.Text=Values.BodyModel<0?"选择相机":CameraFrame.Models[Values.BodyModel].Name;
                head.Width=Math.Max(120,picker.ActualWidth-36);
                System.Windows.Automation.AutomationProperties.SetName(picker,"相机型号 "+title.Text);
            });
            picker.SizeChanged+=delegate{head.Width=Math.Max(120,picker.ActualWidth-36);};
            Space(panel,16);
            var bodySize=Range(panel,"机身大小","body:size",35,88,()=>Values.BodySize,1,"");
            var bodyPosition=Range(panel,"垂直位置","body:y",0,100,()=>Values.BodyY,1,"");
            refreshers.Add(delegate{
                bodySize.IsEnabled=bodyPosition.IsEnabled=Values.BodyModel>=0;
                bodySize.Opacity=bodyPosition.Opacity=bodySize.IsEnabled?1:.38;
            });
        }

        void BuildCameraBackgroundPage(StackPanel panel){
            Heading(panel,"背景材质");
            Swatches(panel,CameraFrame.Backgrounds,"body:finish",()=>Values.BodyBackground,i=>Values.BodyBackground=i);
            Space(panel,16);
            var light=Range(panel,"光影强度","body:light",0,100,()=>Values.BodyLight,1,"");
            ShowWhen(light,()=>Values.BodyBackground!=CameraFrame.White&&Values.BodyBackground!=CameraFrame.Cream);
            Range(panel,"阴影","body:shade",0,100,()=>Values.BodyShade,1,"");
            Space(panel,10);
        }
        void BuildParams(StackPanel panel){
            Toggle(panel,"显示参数","body:info",()=>Values.ShowParams,v=>Values.ShowParams=v);
            var detail=new StackPanel();panel.Children.Add(detail);ShowWhen(detail,()=>Values.ShowParams);
            Choices(detail,new[]{"经典","信息卡"},"body:style",()=>Values.InfoCard?1:0,i=>Values.InfoCard=i==1);
            Space(detail,12);
            Range(detail,"文字大小","body:font",30,150,()=>Values.ParamSize,1,"");
            Space(detail,10);Range(detail,"上下边距","body:inset",0,500,()=>Values.ParamInset,1,"");
            Func<CameraData> meta=()=>Selected<0?new CameraData():Photos[Selected].Metadata??new CameraData();
            var fields=new UniformGrid{Columns=3};detail.Children.Add(fields);
            Func<string>[] values={()=>Values.Aperture,()=>Values.Exposure,()=>Values.Iso},hints={()=>meta().Aperture,()=>meta().Exposure,()=>meta().Iso};string[] titles={"光圈","快门","ISO"};
            for(int k=0;k<3;k++){
                int i=k;var col=new StackPanel{Margin=new Thickness(2,4,4,0)};
                fields.Children.Add(col);col.Children.Add(Text(titles[i],13,Ink,true));Space(col,5);
                PhotoInput(col,values[i],"body:param:"+i,v=>{if(i==0)Values.Aperture=v;else if(i==1)Values.Exposure=v;else Values.Iso=v;},14,hints[i]);
            }
            var extras=new StackPanel();detail.Children.Add(extras);ShowWhen(extras,()=>Values.InfoCard);
            string[] names={"焦距","镜头","地点"};Func<string>[] data={()=>Values.Focal,()=>Values.Lens,()=>Values.Place},defaults={()=>meta().Focal,()=>meta().Lens,()=>""};
            for(int k=0;k<3;k++){
                int i=k;Space(extras,8);extras.Children.Add(Text(names[i],13,Ink,true));Space(extras,4);
                PhotoInput(extras,data[i],"body:param:"+(3+i),v=>{if(i==0)Values.Focal=v;else if(i==1)Values.Lens=v;else Values.Place=v;},i==0?14:48,defaults[i]);
            }
        }

        internal Popup modelPopup;
        void OpenModels(Button picker){
            if(modelPopup!=null)modelPopup.IsOpen=false;
            string[] labels={"Sony","Nikon","LUMIX","RICOH","Canon"};
            int[][] groups={new[]{10,0,11,12,8,6,17,18,1},new[]{14,2,13,3,4,19},new[]{5},new[]{15,16},new[]{20}};
            var menu=new StackPanel{Orientation=Orientation.Horizontal};
            var brands=new StackPanel{Width=picker.ActualWidth*.4};
            var models=new StackPanel();
            var list=new ScrollViewer{Content=models,Width=picker.ActualWidth*.6-12,MaxHeight=346,VerticalScrollBarVisibility=ScrollBarVisibility.Auto,Visibility=Visibility.Collapsed};
            var colors=new StackPanel{Visibility=Visibility.Collapsed,Width=picker.ActualWidth*.23};
            menu.Children.Add(brands);menu.Children.Add(list);menu.Children.Add(colors);
            var popup=modelPopup=new Popup{PlacementTarget=picker,Placement=PlacementMode.Bottom,VerticalOffset=4,AllowsTransparency=true,StaysOpen=false,
                Child=new Border{Background=Brushes.White,BorderBrush=Hair,BorderThickness=new Thickness(1),CornerRadius=new CornerRadius(14),Padding=new Thickness(5),Child=menu}};
            popup.PreviewKeyDown+=delegate(object sender,KeyEventArgs e){if(e.Key==Key.Escape)popup.IsOpen=false;};
            for(int k=0;k<labels.Length;k++){
                int brand=k;
                var b=Pill(labels[k]+"    ›",null,false,"body:brand:"+k);
                b.Height=40;b.Background=Brushes.White;brands.Children.Add(b);
                Action showBrand=delegate{
                    foreach(Button entry in brands.Children)entry.Background=entry==b?Brush("#E1ECDF"):Brushes.White;
                    colors.Visibility=Visibility.Collapsed;brands.Width=picker.ActualWidth*.4;list.Width=picker.ActualWidth*.6-12;
                    models.Children.Clear();
                    foreach(int item in groups[brand]){
                        int id=item;bool finishes=id==6||id==8;
                        bool selected=id==Values.BodyModel||finishes&&Values.BodyModel==id+1;
                        var option=Pill(CameraFrame.Models[id].Name.Replace(labels[brand]+" ","").Replace(" 黑色","")+(finishes?"    ›":selected?"   ✓":""),delegate{
                            if(finishes){
                                brands.Width=picker.ActualWidth*.34;list.Width=picker.ActualWidth*.43-12;
                                foreach(Button entry in models.Children)entry.Background=entry==Buttons["body:model:"+id]?Brush("#E1ECDF"):Brushes.White;
                                colors.Children.Clear();colors.Visibility=Visibility.Visible;
                                for(int n=0;n<2;n++){
                                    int target=id+n;
                                    var swatch=Pill(n==0?"黑色":"银色",delegate{popup.IsOpen=false;Status.Text="";Values.BodyModel=target;Changed();},false,"body:color:"+target);
                                    swatch.Height=38;swatch.Background=target==Values.BodyModel?Brush("#E1ECDF"):Brushes.White;
                                    colors.Children.Add(swatch);
                                }
                                return;
                            }
                            popup.IsOpen=false;Status.Text="";Values.BodyModel=id;Changed();
                        },false,"body:model:"+id);
                        option.Height=38;option.Background=selected?Brush("#E1ECDF"):Brushes.White;
                        models.Children.Add(option);
                    }
                    list.Visibility=Visibility.Visible;list.ScrollToTop();
                };
                b.Click+=delegate{showBrand();};
                int current=Values.BodyModel;
                if(current<0&&brand==0||Array.IndexOf(groups[brand],current==7||current==9?current-1:current)>=0)showBrand();
            }
            RoutedEventHandler close=delegate{popup.IsOpen=false;};picker.Unloaded+=close;popup.Closed+=delegate{picker.Unloaded-=close;};
            popup.IsOpen=true;
        }

        void BuildColorPage(StackPanel panel){
            Heading(panel,"色卡设置");panel.Children.Add(Text("标题",13,Ink,true));Space(panel,8);PhotoInput(panel,()=>Values.ColorTitle,"color:title",v=>Values.ColorTitle=v,60);Space(panel,18);
            Toggle(panel,"相机参数","color:camera",()=>Values.ColorCamera,v=>Values.ColorCamera=v);Space(panel,12);Toggle(panel,"拍摄时间","color:date",()=>Values.ColorDate,v=>Values.ColorDate=v);Space(panel,14);
            var camera=new StackPanel();panel.Children.Add(camera);ShowWhen(camera,()=>Values.ColorCamera);Choices(camera,new[]{"读取 EXIF","自定义"},"camera:mode",()=>Values.CameraCustom?1:0,i=>{Values.CameraCustom=i==1;});Space(camera,12);
            var fields=new StackPanel();camera.Children.Add(fields);ShowWhen(fields,()=>Values.CameraCustom);
            string[] labels={"品牌","型号","焦距","光圈","快门","ISO"};string[] keys={"make","model","focal","aperture","exposure","iso"};Func<string>[] vals={()=>Values.Make,()=>Values.Model,()=>Values.Focal,()=>Values.Aperture,()=>Values.Exposure,()=>Values.Iso};
            for(int i=0;i<6;i++){int id=i;var row=new Grid{Margin=new Thickness(0,0,0,8)};row.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(54)});row.ColumnDefinitions.Add(new ColumnDefinition());row.Children.Add(Text(labels[i],12,Muted,false));var inputPanel=new StackPanel();Grid.SetColumn(inputPanel,1);row.Children.Add(inputPanel);PhotoInput(inputPanel,vals[i],"camera:"+keys[i],v=>{if(id==0)Values.Make=v;if(id==1)Values.Model=v;if(id==2)Values.Focal=v;if(id==3)Values.Aperture=v;if(id==4)Values.Exposure=v;if(id==5)Values.Iso=v;},48);fields.Children.Add(row);}
            var filmRow=new Grid{Margin=new Thickness(0,4,0,8)};filmRow.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(54)});filmRow.ColumnDefinitions.Add(new ColumnDefinition());filmRow.Children.Add(Text("胶卷",12,Muted,false));
            var film=Pill("选择胶卷",ShowFilmPicker,false,"camera:film");film.Height=40;film.Padding=new Thickness(12,0,12,0);Grid.SetColumn(film,1);filmRow.Children.Add(film);fields.Children.Add(filmRow);refreshers.Add(delegate{film.Content=string.IsNullOrWhiteSpace(Values.FilmName)?"选择胶卷  ›":Values.FilmName+"  ›";});
            var info=Text("—",12,Muted,false);info.TextWrapping=TextWrapping.Wrap;camera.Children.Add(info);refreshers.Add(delegate{if(!Values.CameraCustom){var data=Selected>=0?Photos[Selected].Metadata??new CameraData():new CameraData();info.Text=string.Join("\n",new[]{data.Camera,data.Parameters,data.Date}.Where(line=>!string.IsNullOrWhiteSpace(line)));if(info.Text.Length==0)info.Text="—";}info.Visibility=Values.CameraCustom?Visibility.Collapsed:Visibility.Visible;});
        }
        public static readonly string[] CommonFilms={"Kodak Gold 200","Kodak ColorPlus 200","Kodak UltraMax 400","Kodak Ektar 100","Fujifilm 200","Fujifilm 400"};
        public void ShowFilmPicker(){
            if(Busy||Importing||loadingStamp)return;var body=Modal("胶卷","");
            var input=Input(body,Values.FilmName,"film:input",v=>{},"",48);Space(body,14);
            var choices=new UniformGrid{Columns=2};body.Children.Add(choices);
            for(int i=0;i<CommonFilms.Length;i++){string name=CommonFilms[i];var button=Pill(name,delegate{input.Text=name;input.CaretIndex=input.Text.Length;},false,"film:choice:"+i);button.FontSize=11;button.Padding=new Thickness(4,7,4,7);button.Margin=new Thickness(3);choices.Children.Add(button);}
            var row=new UniformGrid{Columns=2,Margin=new Thickness(0,18,0,0)};var cancel=Pill("取消",HideModal,false,"modal:cancel");cancel.Height=40;cancel.Margin=new Thickness(0,0,6,0);row.Children.Add(cancel);
            var done=Pill("确定",delegate{Values.FilmName=System.Text.RegularExpressions.Regex.Replace(input.Text,@"\s+"," ").Trim();HideModal();Changed();},true,"film:confirm");done.Height=40;done.Margin=new Thickness(6,0,0,0);row.Children.Add(done);body.Children.Add(row);input.Focus();
        }
        void SetRange(string key,double value){
            if(key=="margin"){Values.Margin=value/10;Values.RatioLocked=false;if(Values.EqualBorders)Values.VerticalMargin=Values.Margin;}
            if(key=="vertical"){Values.VerticalMargin=value/10;Values.RatioLocked=false;if(Values.EqualBorders)Values.Margin=Values.VerticalMargin;}
            if(key=="corner")Values.Corner=value/10;if(key=="border")Values.Border=value/10;if(key=="shadow")Values.ShadowSize=value/10;if(key=="angle")Values.Angle=(int)value;if(key=="quality")BatchQuality=(int)value;if(key=="frost")Values.FrostBlur=(int)value;
            if(key=="body:size")Values.BodySize=value;
            if(key=="body:y")Values.BodyY=value;
            if(key=="body:light")Values.BodyLight=value;
            if(key=="body:inset")Values.ParamInset=(int)value;
            if(key=="body:font")Values.ParamSize=(int)value;
            if(key=="body:shade")Values.BodyShade=value;
            if(key=="watermark:size")Values.WatermarkSize=(int)value;if(key=="watermark:opacity")Values.WatermarkOpacity=(int)value;if(key=="watermark:margin")Values.WatermarkMargin=value/10;if(key=="watermark:x")Values.WatermarkX=value/10;if(key=="watermark:y")Values.WatermarkY=value/10;
        }
        void RefreshControls(){
            bool was=initializing;initializing=true;try{foreach(var refresh in refreshers)refresh();foreach(var refresh in exportRefreshers)refresh();if(ExportButton==null)return;ExportButton.IsEnabled=Photos.Count>0&&!Importing&&!loadingStamp;ContentArea.IsEnabled=!Busy&&!Importing&&!loadingStamp;settingsNavigation.IsEnabled=ContentArea.IsEnabled;
                Button sync;if(Buttons.TryGetValue("sync:all",out sync))sync.IsEnabled=Photos.Count>1&&!Busy&&!Importing&&!loadingStamp;
                PositionChoice();emptyPreview.Visibility=Photos.Count==0?Visibility.Visible:Visibility.Collapsed;Counter.Text=Selected<0?"":(Selected+1)+" / "+Photos.Count;if(Photos.Count==0){PreviewImage.Source=null;if(Summary!=null)Summary.Text="—";}
            }finally{initializing=was;}
        }
        public void SyncPhotos(){if(Photos.Count<2||Busy||Importing||loadingStamp)return;preloadGeneration++;StoreCurrent();foreach(var photo in Photos){
                var copy=editorMode==CameraFrame.Mode||editorMode==2?StateFor(photo).Copy():Values.Copy();
                if(editorMode==CameraFrame.Mode)copy.CopyCameraAppearance(Values);
                else if(editorMode==2){
                    copy.ColorTitle=Values.ColorTitle;
                    copy.ColorCamera=Values.ColorCamera;
                    copy.ColorDate=Values.ColorDate;
                }
                copy.SourcePath=photo.Path;copy.SourceWidth=photo.Width;copy.SourceHeight=photo.Height;photo.Edits[editorMode]=copy;}Status.Text=(editorMode==CameraFrame.Mode||editorMode==2?"已同步样式 · ":"已同步 ")+Photos.Count+" 张照片";var timer=new System.Windows.Threading.DispatcherTimer{Interval=TimeSpan.FromMilliseconds(1500)};timer.Tick+=delegate{timer.Stop();if(!Busy)Status.Text="";};timer.Start();}
        public void ShowExportSettings(){
            if(Busy||Importing||loadingStamp||Photos.Count==0||ModalLayer.IsVisible)return;
            if(editorMode==CameraFrame.Mode){
                StoreCurrent();
                int pending=Photos.FindIndex(photo=>StateFor(photo).BodyModel<0);
                if(pending>=0){
                    SelectPhoto(pending);ChooseCamera();Status.Text="请先为第 "+(pending+1)+" 张照片选择相机";return;
                }
            }
            exportRefreshers.Clear();var body=Modal("导出设置","应用于全部 "+Photos.Count+" 张照片");Space(body,14);
            var choices=new List<Button>();var segmented=Segments(new[]{"低","中","高"},choices,i=>{if(initializing)return;BatchLongEdge=new[]{1080,2160,4096}[i];UpdateControls();ScheduleRender();},"clarity");body.Children.Add(Text("清晰度",12,Muted,false));Space(body,8);body.Children.Add(segmented);Space(body,12);
            Slider slider;TextBlock label;body.Children.Add(NewSlider("JPG 输出质量",1,100,BatchQuality,1,"quality",out slider,out label));QualitySlider=slider;Summary=Text("—",11,Muted,false);Summary.Margin=new Thickness(0,10,0,0);body.Children.Add(Summary);
            exportRefreshers.Add(delegate{SelectStyle(choices,BatchLongEdge==1080?0:BatchLongEdge==2160?1:2);slider.Value=BatchQuality;label.Text="JPG 输出质量  "+BatchQuality;Buttons["quality:minus"].IsEnabled=BatchQuality>1;Buttons["quality:plus"].IsEnabled=BatchQuality<100;});
            var row=new UniformGrid{Columns=2,Margin=new Thickness(0,20,0,0)};var cancel=Pill("取消",HideModal,false,"modal:cancel");cancel.Height=40;cancel.Margin=new Thickness(0,0,6,0);row.Children.Add(cancel);var save=Pill("选择位置并导出",async delegate{await ExportAll(null,body);},true,"export:confirm");save.Height=40;save.Margin=new Thickness(6,0,0,0);row.Children.Add(save);body.Children.Add(row);
            modalDismiss=delegate{exportRefreshers.Clear();allSliders.Remove(slider);};UpdateControls();ScheduleRender();
        }
        async Task PickWatermark(){if(Busy||Importing||loadingStamp)return;var picker=new OpenFileDialog{Title="导入水印图片",Filter="图片|*.png;*.jpg;*.jpeg;*.bmp;*.webp;*.tif;*.tiff|所有文件|*.*"};if(picker.ShowDialog(this)==true)await ImportWatermark(picker.FileName);}
        public async Task ImportWatermark(string path){if(Busy||Importing||loadingStamp)return;loadingStamp=true;RefreshControls();try{string target=await Task.Run(delegate{string dir=Path.Combine(Program.DataFolder,"watermarks");Directory.CreateDirectory(dir);string file=Path.Combine(dir,Guid.NewGuid().ToString("N")+".png");using(var b=Renderer.Load(path,2048))b.Save(file,System.Drawing.Imaging.ImageFormat.Png);return file;});Values.StampPath=target;Values.WatermarkMode=2;Changed();}catch(Exception ex){ShowNotice("无法导入水印",ex.Message,null,null,null);}finally{loadingStamp=false;RefreshControls();}}
    }
}



