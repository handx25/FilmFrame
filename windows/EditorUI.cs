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
        internal int BatchLongEdge=1080, BatchQuality=95;
        TextBlock modeTitle;
        string lastFolder="";
        readonly List<Slider> allSliders=new List<Slider>();
        readonly List<Action> refreshers=new List<Action>();
        readonly List<Action> exportRefreshers=new List<Action>();
        readonly string[] modeNames={"简约边框","胶片边框","色卡边框","相机边框"};
        Dictionary<string,Slider> ranges=new Dictionary<string,Slider>();
        PresetStore presets;
        bool loadingStamp;
        public Settings StateFor(Photo photo){Settings s;if(!photo.Edits.TryGetValue(editorMode,out s)){s=Settings.Defaults(editorMode);photo.Edits[editorMode]=s;}return s;}
        public void StoreCurrent(){if(Selected>=0&&Selected<Photos.Count){Values.SourcePath=Photos[Selected].Path;Values.SourceWidth=Photos[Selected].Width;Values.SourceHeight=Photos[Selected].Height;Photos[Selected].Edits[editorMode]=Values.Copy();}}
        void RestoreCurrent(){Values=Selected>=0&&Selected<Photos.Count?StateFor(Photos[Selected]).Copy():Settings.Defaults(editorMode);if(Selected>=0){Values.SourcePath=Photos[Selected].Path;Values.SourceWidth=Photos[Selected].Width;Values.SourceHeight=Photos[Selected].Height;}}
        public void EnterEditor(int mode){if(Busy||Importing||loadingStamp)return;preloadGeneration++;StoreCurrent();editorMode=mode;foreach(var photo in Photos)photo.Edits[mode]=Settings.Defaults(mode);RestoreCurrent();panelExpanded=false;currentSection=mode==CameraFrame.Mode?"body":mode==2?"color":"frame";modeTitle.Text=modeNames[mode];homeLayer.Visibility=Visibility.Collapsed;editor.Visibility=Visibility.Visible;BuildSettingsPage(currentSection);revision++;UpdateControls();RebuildThumbnails();ScheduleRender();}
        public void ShowHome(){if(Busy||Importing||loadingStamp)return;preloadGeneration++;StoreCurrent();CancelEstimate();debounce.Stop();editor.Visibility=Visibility.Collapsed;homeLayer.Visibility=Visibility.Visible;}
        void BuildHome(){
            presets=new PresetStore(Program.DataFolder);homeLayer=new Grid{Background=Cream};Grid.SetRow(homeLayer,1);Root.Children.Add(homeLayer);
            var layout=new Grid{Width=1080,Height=620,Margin=new Thickness(30)};layout.RowDefinitions.Add(new RowDefinition{Height=new GridLength(98)});layout.RowDefinitions.Add(new RowDefinition{Height=new GridLength(1,GridUnitType.Star)});layout.RowDefinitions.Add(new RowDefinition{Height=new GridLength(42)});
            var heading=new StackPanel{Margin=new Thickness(8,8,0,0)};heading.Children.Add(Text("FilmFrame",30,Ink,true));layout.Children.Add(heading);
            var version=Text("v1.3.0_win",12,Muted,false);version.HorizontalAlignment=HorizontalAlignment.Right;version.VerticalAlignment=VerticalAlignment.Top;version.Margin=new Thickness(0,24,8,0);layout.Children.Add(version);
            var cards=new UniformGrid{Columns=modeNames.Length};Grid.SetRow(cards,1);layout.Children.Add(cards);
            for(int i=0;i<modeNames.Length;i++){int mode=i;var box=new Grid{Margin=new Thickness(8),Width=220,Height=340};box.RowDefinitions.Add(new RowDefinition());box.RowDefinitions.Add(new RowDefinition{Height=new GridLength(56)});
                var sample=HomeSample(i);var preview=new System.Windows.Controls.Image{Source=sample,Stretch=Stretch.Uniform,Margin=new Thickness(18)};box.Children.Add(new Border{Background=Group,CornerRadius=new CornerRadius(14),Child=preview,Margin=new Thickness(0,0,0,8)});
                var titleRow=new DockPanel{Margin=new Thickness(10,0,10,0)};
                var arrow=Text("›",22,Green,true);DockPanel.SetDock(arrow,Dock.Right);titleRow.Children.Add(arrow);
                titleRow.Children.Add(Text(modeNames[i],17,Ink,true));Grid.SetRow(titleRow,1);box.Children.Add(titleRow);
                var b=Pill("",delegate{EnterEditor(mode);},false,"home:"+i);b.Template=(ControlTemplate)System.Windows.Markup.XamlReader.Parse("<ControlTemplate xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' TargetType='Button'><Border Background='{TemplateBinding Background}' CornerRadius='20' Padding='{TemplateBinding Padding}'><ContentPresenter HorizontalAlignment='Center' VerticalAlignment='Center'/></Border></ControlTemplate>");b.Content=box;b.Background=Brushes.White;b.Padding=new Thickness(6);b.Margin=new Thickness(8);cards.Children.Add(b);
            }
            var view=new Viewbox{Child=layout,Stretch=Stretch.Uniform};homeLayer.Children.Add(view);editor.Visibility=Visibility.Collapsed;
        }
        static readonly Geometry CameraIcon=Geometry.Parse("M 5,6 L 8,6 10,3 14,3 16,6 19,6 Q 22,6 22,9 L 22,17 Q 22,20 19,20 L 5,20 Q 2,20 2,17 L 2,9 Q 2,6 5,6 Z");
        static readonly Geometry BackgroundIcon=Geometry.Parse("M 2,7 L 12,2 22,7 12,12 Z M 2,12 L 12,17 22,12 M 2,17 L 12,22 22,17");

        FrameworkElement CameraNavContent(string key,string label,bool active){
            var ink=active?Brushes.White:Green;
            var pen=new Pen(ink,1.8){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round,LineJoin=PenLineJoin.Round};
            var drawing=new DrawingGroup();
            using(var dc=drawing.Open()){
                dc.DrawRectangle(Brushes.Transparent,null,new Rect(0,0,24,24));
                dc.DrawGeometry(null,pen,key=="body"?CameraIcon:BackgroundIcon);
                if(key=="body")dc.DrawEllipse(null,pen,new Point(12,13),4,4);
            }
            var content=new StackPanel{Orientation=Orientation.Horizontal};
            content.Children.Add(new System.Windows.Controls.Image{Source=new DrawingImage(drawing),Width=20,Height=20,Margin=new Thickness(0,0,6,0)});
            content.Children.Add(Text(label,13,ink,true));
            return content;
        }

        static BitmapSource CameraHomeSample(BitmapSource sample){
            var body=new SolidColorBrush(Color.FromRgb(36,75,59));
            var panel=new SolidColorBrush(Color.FromRgb(235,238,230));
            var visual=new DrawingVisual();
            using(var dc=visual.RenderOpen()){
                dc.DrawRoundedRectangle(body,null,new Rect(10,70,580,280),36,36);
                dc.DrawGeometry(body,null,Geometry.Parse("M 161,78 L 194,10 374,10 407,78 Z"));
                dc.DrawRoundedRectangle(body,null,new Rect(475,46,75,42),11,11);
                dc.DrawRoundedRectangle(panel,null,new Rect(227,30,114,39),8,8);
                dc.DrawRoundedRectangle(panel,null,new Rect(88,104,348,230),9,9);
                dc.DrawImage(sample,new Rect(93,109,338,220));
                dc.DrawEllipse(panel,null,new Point(510,170),15,15);
                dc.DrawEllipse(null,new Pen(panel,7),new Point(510,253),31,31);
            }
            var image=new RenderTargetBitmap(600,360,96,96,PixelFormats.Pbgra32);
            image.Render(visual);
            image.Freeze();
            return image;
        }

        static BitmapSource HomeSample(int mode){
            using(var photo=new System.Drawing.Bitmap(600,400))using(var g=System.Drawing.Graphics.FromImage(photo)){
                g.Clear(System.Drawing.Color.FromArgb(145,169,158));using(var sun=new System.Drawing.SolidBrush(System.Drawing.Color.FromArgb(242,233,199)))g.FillEllipse(sun,440,55,68,68);
                using(var hill=new System.Drawing.SolidBrush(System.Drawing.Color.FromArgb(75,113,93)))g.FillPolygon(hill,new[]{new System.Drawing.Point(0,350),new System.Drawing.Point(185,120),new System.Drawing.Point(370,340),new System.Drawing.Point(535,155),new System.Drawing.Point(600,240),new System.Drawing.Point(600,400),new System.Drawing.Point(0,400)});
                using(var brush=new System.Drawing.SolidBrush(System.Drawing.Color.FromArgb(41,77,60)))g.FillEllipse(brush,-80,315,800,260);
                if(mode==CameraFrame.Mode)return CameraHomeSample(Renderer.ToSource(photo));
                var s=Settings.Defaults(mode);if(mode==0){s.Margin=s.VerticalMargin=5;}using(var image=Renderer.Render(photo,s,540))return Renderer.ToSource(image);
            }
        }
        internal void BuildSettingsPage(string section){
            string previousSection=currentSection;bool was=initializing;initializing=true;currentSection=section;settingsHost.Children.Clear();allSliders.Clear();ranges.Clear();refreshers.Clear();RatioButtons.Clear();CanvasButtons.Clear();BorderColorButtons.Clear();ClarityButtons.Clear();
            settingsNavigation.Children.Clear();
            string[] keys=editorMode==0?new[]{"frame","canvas","watermark"}:editorMode==1?new[]{"frame","watermark"}:editorMode==CameraFrame.Mode?new[]{"body","desk"}:new[]{"color"};
            foreach(var key in keys){
                string target=key;
                string label=key=="body"?"机身":key=="desk"?"背景":key=="canvas"?"画布":key=="watermark"?"水印":"画框";
                var button=Pill(label,delegate{
                    if(Busy||Importing||loadingStamp)return;
                    panelExpanded=!panelExpanded||currentSection!=target;
                    BuildSettingsPage(target);
                    Buttons["section:"+target].Focus();
                },panelExpanded&&key==section,"section:"+key);
                if(editorMode==CameraFrame.Mode){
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
            if(section=="frame")BuildFramePage(panel);else if(section=="canvas")BuildCanvasPage(panel);else if(section=="watermark")BuildWatermarkPage(panel);else if(section=="body")BuildCameraBodyPage(panel);else if(section=="desk")BuildCameraBackgroundPage(panel);else BuildColorPage(panel);
            initializing=was;RefreshControls();
            if(!was&&panelExpanded){var translate=new TranslateTransform();card.RenderTransform=translate;int from=Array.IndexOf(keys,previousSection),to=Array.IndexOf(keys,section);translate.BeginAnimation(TranslateTransform.XProperty,new DoubleAnimation(from<=to?22:-22,0,TimeSpan.FromMilliseconds(200)){EasingFunction=new CubicEase{EasingMode=EasingMode.EaseOut}});card.BeginAnimation(OpacityProperty,new DoubleAnimation(0,1,TimeSpan.FromMilliseconds(160)));}
        }
        static void Space(StackPanel parent,double height){parent.Children.Add(new Border{Height=height});}
        void Heading(StackPanel panel,string title){panel.Children.Add(Text(title,17,Ink,true));Space(panel,16);}
        void Choices(StackPanel panel,string[] labels,string key,Func<int> selected,Action<int> change,int columns=0){
            var list=new List<Button>();var grid=new UniformGrid{Columns=columns==0?labels.Length:columns};for(int i=0;i<labels.Length;i++){int id=i;var b=Pill(labels[i],delegate{if(initializing||Busy||Importing||loadingStamp)return;change(id);Changed();},false,key+":"+i);b.Margin=new Thickness(3);b.Padding=new Thickness(6,6,6,6);b.FontSize=12;list.Add(b);grid.Children.Add(b);}
            panel.Children.Add(new Border{Background=Group,CornerRadius=new CornerRadius(10),Padding=new Thickness(3),Child=grid});refreshers.Add(delegate{SelectStyle(list,selected());});
        }
        ToggleButton Toggle(StackPanel panel,string title,string key,Func<bool> get,Action<bool> change){var toggle=SwitchHeader(panel,title,get(),delegate(bool value){if(initializing)return;change(value);Changed();},key);refreshers.Add(delegate{toggle.IsChecked=get();});return toggle;}
        StackPanel Range(StackPanel panel,string label,string key,double min,double max,Func<double> get,double factor,string suffix){
            Slider slider;TextBlock text;var body=NewSlider(label,min,max,get()/factor,factor,key,out slider,out text);body.Margin=new Thickness(0,0,0,12);panel.Children.Add(body);ranges[key]=slider;
            var minus=Buttons[key+":minus"];var plus=Buttons[key+":plus"];
            refreshers.Add(delegate{if(key=="margin"||key=="vertical")slider.Maximum=Math.Max(max,get()/factor);slider.Value=get()/factor;text.Text=label+"  "+get().ToString(factor<1?"0.0":"0")+suffix;minus.IsEnabled=slider.Value>slider.Minimum;plus.IsEnabled=slider.Value<slider.Maximum;});return body;
        }
        void ShowWhen(FrameworkElement element,Func<bool> visible){refreshers.Add(delegate{element.Visibility=visible()?Visibility.Visible:Visibility.Collapsed;});}
        TextBox Input(StackPanel panel,string value,string key,Action<string> change,string placeholder="",int limit=80){
            var input=new TextBox{Text=value??"",Height=40,Padding=new Thickness(12,0,12,0),VerticalContentAlignment=VerticalAlignment.Center,Background=Group,Foreground=Ink,BorderThickness=new Thickness(0),FontSize=13,MaxLength=limit,ToolTip=placeholder};
            input.Template=(ControlTemplate)System.Windows.Markup.XamlReader.Parse("<ControlTemplate xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' xmlns:x='http://schemas.microsoft.com/winfx/2006/xaml' TargetType='TextBox'><Border CornerRadius='8' Background='{TemplateBinding Background}' BorderBrush='#DAE1D8' BorderThickness='1' Padding='{TemplateBinding Padding}'><Grid><ScrollViewer x:Name='PART_ContentHost' VerticalAlignment='Center'/><TextBlock x:Name='hint' Text='{TemplateBinding ToolTip}' Foreground='#90978F' VerticalAlignment='Center' IsHitTestVisible='False' Visibility='Collapsed'/></Grid></Border><ControlTemplate.Triggers><Trigger Property='Text' Value=''><Setter TargetName='hint' Property='Visibility' Value='Visible'/></Trigger></ControlTemplate.Triggers></ControlTemplate>");
            input.TextChanged+=delegate{if(initializing||Busy||loadingStamp)return;change(input.Text);Changed();};System.Windows.Automation.AutomationProperties.SetName(input,key);input.Tag=key;panel.Children.Add(input);return input;
        }
        void BuildFramePage(StackPanel panel){
            Heading(panel,"画框");
            if(editorMode==0){Toggle(panel,"横竖边框等宽","equal",()=>Values.EqualBorders,v=>{Values.EqualBorders=v;Values.RatioLocked=false;if(v)Values.VerticalMargin=Values.Margin;});Space(panel,12);}
            Range(panel,editorMode==0?"横向边框粗细":"最小留白","margin",0,editorMode==0?500:250,()=>Values.Margin,.1,"");
            if(editorMode==0){var vertical=Range(panel,"竖向边框粗细","vertical",0,500,()=>Values.VerticalMargin,.1,"");ShowWhen(vertical,()=>!Values.EqualBorders);}
            Range(panel,"照片圆角","corner",0,500,()=>Values.Corner,.1,"");
            if(editorMode==1){
            BorderSwitch=Toggle(panel,"添加边框","border-switch",()=>Values.BorderEnabled,v=>Values.BorderEnabled=v);Space(panel,10);
            var bd=new StackPanel();panel.Children.Add(bd);BorderDetails=bd;Range(bd,"边框粗细","border",0,50,()=>Values.Border,.1,"");Choices(bd,new[]{"黑色","白色"},"border-color",()=>Values.BorderColor,i=>Values.BorderColor=i);ShowWhen(bd,()=>Values.BorderEnabled);Space(panel,16);
            }
            ShadowSwitch=Toggle(panel,"添加阴影","shadow-switch",()=>Values.ShadowEnabled,v=>Values.ShadowEnabled=v);Space(panel,10);
            var sd=new StackPanel();panel.Children.Add(sd);ShadowDetails=sd;Range(sd,"阴影大小","shadow",0,100,()=>Values.ShadowSize,.1,"");Range(sd,"阴影角度","angle",0,360,()=>Values.Angle,1,"°");ShowWhen(sd,()=>Values.ShadowEnabled);
        }
        void BuildCanvasPage(StackPanel panel){
            Heading(panel,"画布比例");Choices(panel,Renderer.Ratios,"ratio",()=>Values.RatioLocked?Values.Ratio:-1,i=>{Values.Ratio=i;Values.RatioLocked=true;Values.EqualBorders=false;if(Selected>=0){var m=EditorRenderer.Margins(new System.Drawing.Size(Photos[Selected].Width,Photos[Selected].Height),Values);Values.Margin=Math.Round(m[0],1);Values.VerticalMargin=Math.Round(m[1],1);}},4);
            var free=Text("自由比例",12,Muted,false);free.Margin=new Thickness(0,10,0,0);panel.Children.Add(free);ShowWhen(free,()=>!Values.RatioLocked);Space(panel,24);
            Heading(panel,"画布颜色");Choices(panel,new[]{"白色","黑色","毛玻璃"},"canvas",()=>Values.Background,i=>Values.Background=i);Space(panel,14);
            var frost=Range(panel,"毛玻璃模糊度","frost",0,100,()=>Values.FrostBlur,1,"");ShowWhen(frost,()=>Values.Background==2);
        }
        void BuildWatermarkPage(StackPanel panel){
            Heading(panel,"水印");BuildPresetControls(panel,0);
            Choices(panel,new[]{"关闭","文字","图片"},"watermark:mode",()=>Values.WatermarkMode,i=>Values.WatermarkMode=i);Space(panel,14);
            var details=new StackPanel();panel.Children.Add(details);ShowWhen(details,()=>Values.WatermarkMode!=0);
            var textPart=new StackPanel();details.Children.Add(textPart);Input(textPart,Values.WatermarkText,"watermark:text",v=>Values.WatermarkText=v);Space(textPart,12);Choices(textPart,new[]{"黑色","白色"},"watermark:color",()=>Values.WatermarkColor,i=>Values.WatermarkColor=i);Space(textPart,12);Toggle(textPart,"文字加粗","watermark:bold",()=>Values.WatermarkBold,v=>Values.WatermarkBold=v);ShowWhen(textPart,()=>Values.WatermarkMode==1);
            var import=Pill("导入图片",async delegate{await PickWatermark();},false,"watermark:image");import.Height=40;details.Children.Add(import);ShowWhen(import,()=>Values.WatermarkMode==2);refreshers.Add(delegate{import.Content=loadingStamp?"正在读取…":string.IsNullOrEmpty(Values.StampPath)?"导入图片":"更换图片";});Space(details,14);
            Range(details,"水印大小","watermark:size",10,70,()=>Values.WatermarkSize,1,"");Range(details,"不透明度","watermark:opacity",10,100,()=>Values.WatermarkOpacity,1,"");
            details.Children.Add(Text("位置",13,Ink,true));Space(details,8);
            if(editorMode==1){Choices(details,new[]{"左下","下中","右下"},"watermark:position",()=>Values.WatermarkPosition%3,i=>{Values.WatermarkPosition=6+i;Values.WatermarkX=i*50;Values.WatermarkY=100;});Space(details,14);Range(details,"边缘位置","watermark:margin",0,1000,()=>Values.WatermarkMargin,.1,"");}
            else {Choices(details,new[]{"左上","上中","右上","左中","居中","右中","左下","下中","右下"},"watermark:position",()=>Math.Abs(Values.WatermarkX-Values.WatermarkPosition%3*50)<.01&&Math.Abs(Values.WatermarkY-Values.WatermarkPosition/3*50)<.01?Values.WatermarkPosition:-1,i=>{Values.WatermarkPosition=i;Values.WatermarkX=i%3*50;Values.WatermarkY=i/3*50;},3);Space(details,14);Range(details,"水平位置","watermark:x",0,1000,()=>Values.WatermarkX,.1,"");Range(details,"垂直位置","watermark:y",0,1000,()=>Values.WatermarkY,.1,"");}
        }
        void BuildCameraBodyPage(StackPanel panel){
            panel.Children.Add(Text("相机型号",14,Ink,true));
            Space(panel,8);
            var picker=new ComboBox {
                ItemsSource=CameraFrame.Models.Select(model=>model.Name).ToArray(),SelectedIndex=Values.BodyModel,
                Height=42,MaxDropDownHeight=240,FontSize=13,Tag="body:model"
            };
            System.Windows.Automation.AutomationProperties.SetName(picker,"相机型号");
            picker.Style=(Style)System.Windows.Markup.XamlReader.Parse(CameraPickerStyle);
            picker.SelectionChanged+=delegate {
                if(initializing||Busy||Importing||picker.SelectedIndex<0)return;
                Values.BodyModel=picker.SelectedIndex;
                Changed();
            };
            panel.Children.Add(picker);
            refreshers.Add(delegate{picker.SelectedIndex=Values.BodyModel;});
            Space(panel,16);
            Range(panel,"机身大小","body:size",35,88,()=>Values.BodySize,1,"%");
            Range(panel,"垂直位置","body:y",0,100,()=>Values.BodyY,1,"%");
        }

        void BuildCameraBackgroundPage(StackPanel panel){
            Heading(panel,"背景材质");
            Choices(panel,CameraFrame.Backgrounds,"body:finish",()=>Values.BodyBackground,i=>Values.BodyBackground=i,2);
            Space(panel,16);
            var light=Range(panel,"光影强度","body:light",0,100,()=>Values.BodyLight,1,"%");
            ShowWhen(light,()=>Values.BodyBackground!=CameraFrame.White);
            Range(panel,"阴影","body:shade",0,100,()=>Values.BodyShade,1,"%");
        }

        const string CameraPickerStyle=@"<Style xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' xmlns:x='http://schemas.microsoft.com/winfx/2006/xaml' TargetType='ComboBox'>
            <Setter Property='Foreground' Value='#202A24'/>
            <Setter Property='ItemContainerStyle'>
                <Setter.Value><Style TargetType='ComboBoxItem'>
                    <Setter Property='Padding' Value='12,8'/>
                    <Setter Property='Template'><Setter.Value><ControlTemplate TargetType='ComboBoxItem'>
                        <Border x:Name='row' Background='Transparent' CornerRadius='8' Padding='{TemplateBinding Padding}'><ContentPresenter/></Border>
                        <ControlTemplate.Triggers>
                            <Trigger Property='IsHighlighted' Value='True'><Setter TargetName='row' Property='Background' Value='#F0F1EB'/></Trigger>
                            <Trigger Property='IsSelected' Value='True'><Setter TargetName='row' Property='Background' Value='#E1ECDF'/></Trigger>
                        </ControlTemplate.Triggers>
                    </ControlTemplate></Setter.Value></Setter>
                </Style></Setter.Value>
            </Setter>
            <Setter Property='Template'><Setter.Value><ControlTemplate TargetType='ComboBox'>
                <Grid>
                    <ToggleButton x:Name='pickerButton' Focusable='False' ClickMode='Press' IsChecked='{Binding IsDropDownOpen, Mode=TwoWay, RelativeSource={RelativeSource TemplatedParent}}'>
                        <ToggleButton.Template><ControlTemplate TargetType='ToggleButton'>
                            <Border Background='#F0F1EB' BorderBrush='#DAE1D8' BorderThickness='1' CornerRadius='12'>
                                <Path Data='M 0,0 L 4,4 L 8,0' Stroke='#246950' StrokeThickness='1.5' HorizontalAlignment='Right' VerticalAlignment='Center' Margin='0,0,14,0'/>
                            </Border>
                        </ControlTemplate></ToggleButton.Template>
                    </ToggleButton>
                    <ContentPresenter Content='{TemplateBinding SelectionBoxItem}' IsHitTestVisible='False' VerticalAlignment='Center' Margin='12,0,28,0'/>
                    <Popup x:Name='PART_Popup' Placement='Bottom' AllowsTransparency='True' Focusable='False' IsOpen='{TemplateBinding IsDropDownOpen}'>
                        <Border Background='White' BorderBrush='#DAE1D8' BorderThickness='1' CornerRadius='12' Padding='4'
                                MinWidth='{TemplateBinding ActualWidth}' MaxHeight='{TemplateBinding MaxDropDownHeight}'>
                            <ScrollViewer VerticalScrollBarVisibility='Auto' HorizontalScrollBarVisibility='Disabled'><ItemsPresenter/></ScrollViewer>
                        </Border>
                    </Popup>
                </Grid>
                <ControlTemplate.Triggers>
                    <Trigger Property='IsKeyboardFocused' Value='True'><Setter TargetName='pickerButton' Property='Opacity' Value='.78'/></Trigger>
                </ControlTemplate.Triggers>
            </ControlTemplate></Setter.Value></Setter>
        </Style>";

        void BuildColorPage(StackPanel panel){
            Heading(panel,"色卡设置");BuildPresetControls(panel,2);panel.Children.Add(Text("标题",13,Ink,true));Space(panel,8);Input(panel,Values.ColorTitle,"color:title",v=>Values.ColorTitle=v,"",60);Space(panel,18);
            Toggle(panel,"相机参数","color:camera",()=>Values.ColorCamera,v=>Values.ColorCamera=v);Space(panel,12);Toggle(panel,"拍摄时间","color:date",()=>Values.ColorDate,v=>Values.ColorDate=v);Space(panel,14);
            var camera=new StackPanel();panel.Children.Add(camera);ShowWhen(camera,()=>Values.ColorCamera);Choices(camera,new[]{"读取 EXIF","自定义"},"camera:mode",()=>Values.CameraCustom?1:0,i=>{Values.CameraCustom=i==1;});Space(camera,12);
            var fields=new StackPanel();camera.Children.Add(fields);ShowWhen(fields,()=>Values.CameraCustom);
            string[] labels={"品牌","型号","焦距","光圈","快门","ISO"};string[] keys={"make","model","focal","aperture","exposure","iso"};string[] vals={Values.Make,Values.Model,Values.Focal,Values.Aperture,Values.Exposure,Values.Iso};
            for(int i=0;i<6;i++){int id=i;var row=new Grid{Margin=new Thickness(0,0,0,8)};row.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(54)});row.ColumnDefinitions.Add(new ColumnDefinition());row.Children.Add(Text(labels[i],12,Muted,false));var inputPanel=new StackPanel();Grid.SetColumn(inputPanel,1);row.Children.Add(inputPanel);Input(inputPanel,vals[i],"camera:"+keys[i],v=>{if(id==0)Values.Make=v;if(id==1)Values.Model=v;if(id==2)Values.Focal=v;if(id==3)Values.Aperture=v;if(id==4)Values.Exposure=v;if(id==5)Values.Iso=v;},"",48);fields.Children.Add(row);}
            var filmRow=new Grid{Margin=new Thickness(0,4,0,8)};filmRow.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(54)});filmRow.ColumnDefinitions.Add(new ColumnDefinition());filmRow.Children.Add(Text("胶卷",12,Muted,false));
            var film=Pill("选择胶卷",ShowFilmPicker,false,"camera:film");film.Height=40;film.Padding=new Thickness(12,0,12,0);Grid.SetColumn(film,1);filmRow.Children.Add(film);fields.Children.Add(filmRow);refreshers.Add(delegate{film.Content=string.IsNullOrWhiteSpace(Values.FilmName)?"选择胶卷  ›":Values.FilmName+"  ›";});
            var info=Text("—",12,Muted,false);info.TextWrapping=TextWrapping.Wrap;camera.Children.Add(info);refreshers.Add(delegate{if(!Values.CameraCustom){var data=Selected>=0?Photos[Selected].Metadata??new CameraData():new CameraData();info.Text=data.Camera+(data.Parameters.Length>0?"\n"+data.Parameters:"");if(info.Text.Length==0)info.Text="—";}info.Visibility=Values.CameraCustom?Visibility.Collapsed:Visibility.Visible;});
        }
        public static readonly string[] CommonFilms={"Kodak Gold 200","Kodak ColorPlus 200","Kodak UltraMax 400","Kodak Ektar 100","Fujifilm 200","Fujifilm 400"};
        public void ShowFilmPicker(){
            if(Busy||Importing||loadingStamp)return;var body=Modal("胶卷","");
            var input=Input(body,Values.FilmName,"film:input",v=>{},"",60);Space(body,14);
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
            if(key=="body:shade")Values.BodyShade=value;
            if(key=="watermark:size")Values.WatermarkSize=(int)value;if(key=="watermark:opacity")Values.WatermarkOpacity=(int)value;if(key=="watermark:margin")Values.WatermarkMargin=value/10;if(key=="watermark:x")Values.WatermarkX=value/10;if(key=="watermark:y")Values.WatermarkY=value/10;
        }
        void RefreshControls(){
            bool was=initializing;initializing=true;try{foreach(var refresh in refreshers)refresh();foreach(var refresh in exportRefreshers)refresh();if(ExportButton==null)return;ExportButton.IsEnabled=Photos.Count>0&&!Importing&&!loadingStamp;ContentArea.IsEnabled=!Busy&&!Importing&&!loadingStamp;settingsNavigation.IsEnabled=ContentArea.IsEnabled;
                Button sync;if(Buttons.TryGetValue("sync:all",out sync))sync.IsEnabled=Photos.Count>1&&!Busy&&!Importing&&!loadingStamp;
                emptyPreview.Visibility=Photos.Count==0?Visibility.Visible:Visibility.Collapsed;Counter.Text=Selected<0?"":(Selected+1)+" / "+Photos.Count;if(Photos.Count==0){PreviewImage.Source=null;if(Summary!=null)Summary.Text="—";}
            }finally{initializing=was;}
        }
        public void SyncPhotos(){if(Photos.Count<2||Busy||Importing||loadingStamp)return;preloadGeneration++;StoreCurrent();foreach(var photo in Photos){var copy=Values.Copy();copy.SourcePath=photo.Path;copy.SourceWidth=photo.Width;copy.SourceHeight=photo.Height;photo.Edits[editorMode]=copy;}Status.Text="已同步 "+Photos.Count+" 张照片";var timer=new System.Windows.Threading.DispatcherTimer{Interval=TimeSpan.FromMilliseconds(1500)};timer.Tick+=delegate{timer.Stop();if(!Busy)Status.Text="";};timer.Start();}
        public void ShowExportSettings(){
            if(Busy||Importing||loadingStamp||Photos.Count==0||ModalLayer.IsVisible)return;exportRefreshers.Clear();var body=Modal("导出设置","应用于全部 "+Photos.Count+" 张照片");Space(body,14);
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
