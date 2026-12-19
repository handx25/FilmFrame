using System;
using System.IO;
using System.Linq;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.Reflection;
using System.Threading;
using System.Threading.Tasks;
using System.Xml.Serialization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
using System.Windows.Input;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using System.Windows.Data;
using System.Globalization;
using Microsoft.Win32;
using System.Windows.Shell;

[assembly: AssemblyTitle("FilmFrame")]
[assembly: AssemblyDescription("FilmFrame photo framing for Windows")]
[assembly: AssemblyCompany("FilmFrame")]
[assembly: AssemblyProduct("FilmFrame")]
[assembly: AssemblyVersion("1.3.1.0")]
[assembly: AssemblyFileVersion("1.3.1.0")]
[assembly: AssemblyInformationalVersion("1.3.1_win")]

namespace FilmFrame {
    public class PillRadius:IValueConverter {
        public object Convert(object value,Type target,object parameter,CultureInfo culture){return new CornerRadius(Math.Max(0,Math.Min(8,(double)value/2)));}
        public object ConvertBack(object value,Type target,object parameter,CultureInfo culture){throw new NotSupportedException();}
    }
    public static class Program {
        public static string DataFolder;
        public static FontFamily Font;
        [STAThread] public static int Main(string[] args) {
            bool test=args.Length>0 && args[0]=="--self-test";
            DataFolder=test?Path.Combine(Path.GetFullPath(args[1]),"app-data"):Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"FilmFrame");
            try {
                Directory.CreateDirectory(DataFolder);PrepareFonts();
                var app=new Application();app.ShutdownMode=ShutdownMode.OnMainWindowClose;
                SynchronizationContext.SetSynchronizationContext(new DispatcherSynchronizationContext(app.Dispatcher));
                app.Resources=(ResourceDictionary)XamlReader.Parse(Styles.Replace("$ASSEMBLY$",Assembly.GetExecutingAssembly().GetName().Name));
                if(test) return SelfTest.Run(Path.GetFullPath(args[1]),app);
                var main=new MainWindow(false);app.MainWindow=main;main.Show();app.Run();return 0;
            } catch(Exception error) {
                try {Directory.CreateDirectory(DataFolder);File.WriteAllText(Path.Combine(DataFolder,"error.log"),error.ToString());}catch{}
                if(test) {File.WriteAllText(Path.Combine(Path.GetFullPath(args[1]),"fatal.txt"),error.ToString());return 1;}
                MessageBox.Show("FilmFrame 暂时无法打开。请查看本地日志：\n"+Path.Combine(DataFolder,"error.log"),"FilmFrame",MessageBoxButton.OK,MessageBoxImage.Information);return 1;
            }
        }
        static void PrepareFonts() {
            string folder=Path.Combine(DataFolder,"fonts-1.8.1");Directory.CreateDirectory(folder);
            var assembly=Assembly.GetExecutingAssembly();
            foreach(string resource in assembly.GetManifestResourceNames()) {
                string name=resource.Substring("FilmFrame.Assets.".Length),path=Path.Combine(folder,name);
                using(var input=assembly.GetManifestResourceStream(resource)) {
                    if(!File.Exists(path)||new FileInfo(path).Length!=input.Length) using(var output=File.Create(path))input.CopyTo(output);
                }
            }
            string uri=new Uri(folder+Path.DirectorySeparatorChar).AbsoluteUri;
            Font=new FontFamily();
            Font.FamilyMaps.Add(new FontFamilyMap { Unicode="0000-024F,2000-206F", Target=uri+"#FilmFrame UI Latin" });
            Font.FamilyMaps.Add(new FontFamilyMap { Target=uri+"#FilmFrame UI SC, Microsoft YaHei UI" });
        }
        public static readonly string Styles=@"
<ResourceDictionary xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' xmlns:x='http://schemas.microsoft.com/winfx/2006/xaml' xmlns:local='clr-namespace:FilmFrame;assembly=$ASSEMBLY$'>
 <local:PillRadius x:Key='PillRadius'/>
 <Style x:Key='Pill' TargetType='Button'>
  <Setter Property='Foreground' Value='#246950'/><Setter Property='Background' Value='#F0F1EB'/><Setter Property='BorderThickness' Value='0'/><Setter Property='Padding' Value='16,8'/><Setter Property='Cursor' Value='Hand'/><Setter Property='FontWeight' Value='SemiBold'/><Setter Property='FontSize' Value='13'/><Setter Property='MinHeight' Value='34'/><Setter Property='FocusVisualStyle' Value='{x:Null}'/>
  <Setter Property='Template'><Setter.Value><ControlTemplate TargetType='Button'><Border x:Name='body' Background='{TemplateBinding Background}' CornerRadius='{Binding ActualHeight, RelativeSource={RelativeSource Self}, Converter={StaticResource PillRadius}}' Padding='{TemplateBinding Padding}'><ContentPresenter HorizontalAlignment='Center' VerticalAlignment='Center'/></Border><ControlTemplate.Triggers><Trigger Property='IsMouseOver' Value='True'><Setter TargetName='body' Property='Opacity' Value='.82'/></Trigger><Trigger Property='IsPressed' Value='True'><Setter TargetName='body' Property='Opacity' Value='.65'/></Trigger><Trigger Property='IsKeyboardFocused' Value='True'><Setter TargetName='body' Property='BorderBrush' Value='#246950'/><Setter TargetName='body' Property='BorderThickness' Value='1'/></Trigger><Trigger Property='IsEnabled' Value='False'><Setter TargetName='body' Property='Opacity' Value='.38'/></Trigger></ControlTemplate.Triggers></ControlTemplate></Setter.Value></Setter>
 </Style>
 <Style x:Key='Switch' TargetType='ToggleButton'>
  <Setter Property='Width' Value='48'/><Setter Property='Height' Value='28'/><Setter Property='Cursor' Value='Hand'/><Setter Property='FocusVisualStyle' Value='{x:Null}'/>
  <Setter Property='Template'><Setter.Value><ControlTemplate TargetType='ToggleButton'><Grid Background='Transparent'><Border x:Name='track' Background='#E4E7DF' CornerRadius='14'/><Border x:Name='thumb' Width='22' Height='22' Background='White' CornerRadius='11' HorizontalAlignment='Left' Margin='3,0,0,0'><Border.RenderTransform><TranslateTransform/></Border.RenderTransform></Border></Grid><ControlTemplate.Triggers><Trigger Property='IsChecked' Value='True'><Setter TargetName='track' Property='Background' Value='#246950'/><Trigger.EnterActions><BeginStoryboard><Storyboard><DoubleAnimation Storyboard.TargetName='thumb' Storyboard.TargetProperty='(UIElement.RenderTransform).(TranslateTransform.X)' To='20' Duration='0:0:0.14'/></Storyboard></BeginStoryboard></Trigger.EnterActions><Trigger.ExitActions><BeginStoryboard><Storyboard><DoubleAnimation Storyboard.TargetName='thumb' Storyboard.TargetProperty='(UIElement.RenderTransform).(TranslateTransform.X)' To='0' Duration='0:0:0.14'/></Storyboard></BeginStoryboard></Trigger.ExitActions></Trigger><Trigger Property='IsKeyboardFocused' Value='True'><Setter TargetName='track' Property='BorderBrush' Value='#246950'/><Setter TargetName='track' Property='BorderThickness' Value='1'/></Trigger><Trigger Property='IsEnabled' Value='False'><Setter Property='Opacity' Value='.4'/></Trigger></ControlTemplate.Triggers></ControlTemplate></Setter.Value></Setter>
 </Style>
 <Style x:Key='Range' TargetType='Slider'>
  <Setter Property='Height' Value='32'/><Setter Property='IsMoveToPointEnabled' Value='True'/><Setter Property='VerticalAlignment' Value='Center'/>
  <Setter Property='Template'><Setter.Value><ControlTemplate TargetType='Slider'><Grid Margin='10,0'><Border Background='#E4E7DF' Height='4' CornerRadius='2' VerticalAlignment='Center'/><Track x:Name='PART_Track'><Track.DecreaseRepeatButton><RepeatButton Command='Slider.DecreaseLarge'><RepeatButton.Template><ControlTemplate><Border Background='#246950' Height='4' CornerRadius='2'/></ControlTemplate></RepeatButton.Template></RepeatButton></Track.DecreaseRepeatButton><Track.Thumb><Thumb Width='20' Height='20'><Thumb.Template><ControlTemplate><Border Background='White' BorderBrush='#D8DDD5' BorderThickness='1' CornerRadius='10'/></ControlTemplate></Thumb.Template></Thumb></Track.Thumb><Track.IncreaseRepeatButton><RepeatButton Command='Slider.IncreaseLarge'><RepeatButton.Template><ControlTemplate><Border Background='Transparent'/></ControlTemplate></RepeatButton.Template></RepeatButton></Track.IncreaseRepeatButton></Track></Grid></ControlTemplate></Setter.Value></Setter>
 </Style>
 <Style x:Key='ScrollThumb' TargetType='Thumb'><Setter Property='Template'><Setter.Value><ControlTemplate TargetType='Thumb'><Border Background='#BEC9BE' CornerRadius='3' Margin='1'/></ControlTemplate></Setter.Value></Setter></Style>
 <Style TargetType='ScrollBar'>
  <Setter Property='Width' Value='6'/><Setter Property='MinWidth' Value='6'/><Setter Property='Background' Value='Transparent'/>
  <Setter Property='Template'><Setter.Value><ControlTemplate TargetType='ScrollBar'><Grid Background='Transparent'><Track x:Name='PART_Track' Orientation='{TemplateBinding Orientation}' IsDirectionReversed='True'><Track.DecreaseRepeatButton><RepeatButton Command='ScrollBar.PageUpCommand'><RepeatButton.Template><ControlTemplate><Border Background='Transparent'/></ControlTemplate></RepeatButton.Template></RepeatButton></Track.DecreaseRepeatButton><Track.Thumb><Thumb x:Name='scrollThumb' Style='{StaticResource ScrollThumb}' MinHeight='16' MinWidth='6'/></Track.Thumb><Track.IncreaseRepeatButton><RepeatButton Command='ScrollBar.PageDownCommand'><RepeatButton.Template><ControlTemplate><Border Background='Transparent'/></ControlTemplate></RepeatButton.Template></RepeatButton></Track.IncreaseRepeatButton></Track></Grid><ControlTemplate.Triggers><Trigger Property='Orientation' Value='Horizontal'><Setter TargetName='PART_Track' Property='IsDirectionReversed' Value='False'/><Setter TargetName='scrollThumb' Property='MinHeight' Value='6'/><Setter TargetName='scrollThumb' Property='MinWidth' Value='16'/></Trigger></ControlTemplate.Triggers></ControlTemplate></Setter.Value></Setter>
  <Style.Triggers><Trigger Property='Orientation' Value='Horizontal'><Setter Property='Width' Value='Auto'/><Setter Property='Height' Value='6'/><Setter Property='MinHeight' Value='6'/></Trigger></Style.Triggers>
 </Style>
 <Style TargetType='ProgressBar'><Setter Property='Template'><Setter.Value><ControlTemplate TargetType='ProgressBar'><Grid><Border x:Name='PART_Track' Background='#E4E7DF' CornerRadius='2'/><Border x:Name='PART_Indicator' Background='#246950' CornerRadius='2' HorizontalAlignment='Left'/></Grid></ControlTemplate></Setter.Value></Setter></Style>
</ResourceDictionary>";
    }
    public sealed class Photo {
        public string Path;
        public BitmapSource Thumb;
        public int Width,Height;
        public CameraData Metadata;
        public Dictionary<int,Settings> Edits=new Dictionary<int,Settings>();
    }
    public partial class MainWindow:Window {
        public static readonly Brush Green=Brush("#246950"),Ink=Brush("#1D2821"),Muted=Brush("#707871"),Cream=Brush("#F5F5F0"),Group=Brush("#F0F1EB"),Hair=Brush("#E7E9E1");
        public readonly List<Photo> Photos=new List<Photo>();
        public Settings Values;
        public int Selected=-1;
        public bool Busy, Importing;
        public Grid Root,ModalLayer;
        public FrameworkElement ContentArea;
        public LivePreview PreviewImage;
        public StackPanel ThumbnailRow;
        public TextBlock Summary,Counter,Status;
        public Button ExportButton;
        StackPanel exportBody;
        StackPanel exportActions;
        TextBlock exportStatus;
        public Slider MarginSlider,BorderSlider,ShadowSlider,AngleSlider,QualitySlider;
        public ToggleButton BorderSwitch,ShadowSwitch;
        public FrameworkElement BorderDetails,ShadowDetails;
        public List<Button> RatioButtons=new List<Button>(),CanvasButtons=new List<Button>(),BorderColorButtons=new List<Button>(),ClarityButtons=new List<Button>();
        public readonly Dictionary<string,Button> Buttons=new Dictionary<string,Button>();
        public string LastExportFolder;
        public Func<string> SelectDestination;
        Grid editor,workspace;
        StackPanel emptyPreview;
        DispatcherTimer debounce,saveTimer;
        SemaphoreSlim renderGate=new SemaphoreSlim(1,1);
        SemaphoreSlim previewGate=new SemaphoreSlim(1,1);

        Task previewTask;
        string previewTaskKey;
        CancellationTokenSource estimateCancellation;
        public int PreviewDecodeCount,EstimateCount,PreferencesWriteCount;
        static readonly XmlSerializer settingsSerializer=new XmlSerializer(typeof(Settings));
        int revision;
        bool initializing=true,closed,cancelExport;
        TaskCompletionSource<bool> exportPause;
        Action modalDismiss;
        Grid splash;
        Border windowShell;
        WindowChrome windowChrome;
        WindowDot[] windowDots;
        public MainWindow(bool test) {
            lastFolder=LoadSettings().OutputFolder;Values=Settings.Defaults(0);SelectDestination=ChooseFolder;
            Icon=new IconBitmapDecoder(new Uri(Path.Combine(Program.DataFolder,"fonts-1.8.1","FilmFrame.ico")),BitmapCreateOptions.PreservePixelFormat,BitmapCacheOption.OnLoad).Frames.OrderByDescending(frame=>frame.PixelWidth).First();Title="FilmFrame";Width=1160;Height=740;MinWidth=960;MinHeight=620;
            WindowStartupLocation=WindowStartupLocation.CenterScreen;Background=Cream;FontFamily=Program.Font;Foreground=Ink;
            WindowStyle=WindowStyle.None;ResizeMode=ResizeMode.CanResize;
            windowChrome=new WindowChrome {CaptionHeight=38,ResizeBorderThickness=new Thickness(6),CornerRadius=new CornerRadius(20),GlassFrameThickness=new Thickness(0),UseAeroCaptionButtons=false};
            SourceInitialized+=delegate {
                var handle=new System.Windows.Interop.WindowInteropHelper(this).Handle;
                System.Windows.Interop.HwndSource.FromHwnd(handle).AddHook(MacWindowBounds.Hook);
                WindowChrome.SetWindowChrome(this,windowChrome);
            };
            UseLayoutRounding=true;SnapsToDevicePixels=true;
            var area=SystemParameters.WorkArea;
            if(!test) {Width=Math.Min(1160,area.Width);Height=Math.Min(740,area.Height);}
            Root=new Grid {Background=Cream};Root.RowDefinitions.Add(new RowDefinition{Height=new GridLength(38)});Root.RowDefinitions.Add(new RowDefinition());
            windowShell=new Border {Child=Root,Background=Cream,CornerRadius=new CornerRadius(20),BorderBrush=Hair,BorderThickness=new Thickness(1)};Content=windowShell;
            BuildWindowBar();Root.SizeChanged+=delegate {UpdateWindowShape();};StateChanged+=delegate {UpdateWindowShape();};
            Activated+=delegate {SetDotsActive(true);};Deactivated+=delegate {SetDotsActive(false);};
            editor=new Grid {Width=1120,Height=660,Margin=new Thickness(20,8,20,12)};
            var viewbox=new Viewbox {Child=editor,Stretch=Stretch.Uniform};Grid.SetRow(viewbox,1);Root.Children.Add(viewbox);
            editor.RowDefinitions.Add(new RowDefinition{Height=new GridLength(50)});editor.RowDefinitions.Add(new RowDefinition{Height=new GridLength(1,GridUnitType.Star)});
            BuildHeader();BuildBody();BuildHome();
            ModalLayer=new Grid {Visibility=Visibility.Collapsed,Background=new SolidColorBrush(Color.FromArgb(65,29,40,33))};Grid.SetRow(ModalLayer,1);Root.Children.Add(ModalLayer);
            AllowDrop=true;DragOver+=delegate(object sender,DragEventArgs e) {e.Effects=e.Data.GetDataPresent(DataFormats.FileDrop)&&!Busy&&!Importing&&!loadingStamp?DragDropEffects.Copy:DragDropEffects.None;e.Handled=true;};
            Drop+=async delegate(object sender,DragEventArgs e) {if(e.Data.GetDataPresent(DataFormats.FileDrop)&&!Busy&&!Importing&&!loadingStamp)await AddPaths((string[])e.Data.GetData(DataFormats.FileDrop));};
            PreviewKeyDown+=OnKey;
            Closing+=OnClosing;
            debounce=new DispatcherTimer(DispatcherPriority.Background) {Interval=TimeSpan.FromMilliseconds(600)};
            debounce.Tick+=async delegate {if(IsAdjusting())return;debounce.Stop();await EstimateCurrent();};
            saveTimer=new DispatcherTimer(DispatcherPriority.Background) {Interval=TimeSpan.FromMilliseconds(600)};
            saveTimer.Tick+=delegate {if(IsAdjusting())return;saveTimer.Stop();SaveSettings();};
            initializing=false;UpdateControls();RebuildThumbnails();
            if(!test) ShowSplash();
        }
        public static Brush Brush(string hex) {return new SolidColorBrush((Color)ColorConverter.ConvertFromString(hex));}
        static TextBlock Text(string value,double size,Brush color,bool bold) {return new TextBlock {Text=value,FontSize=size,Foreground=color,FontWeight=bold?FontWeights.SemiBold:FontWeights.Normal,VerticalAlignment=VerticalAlignment.Center};}
        public Button Pill(string text,Action action,bool primary,string key) {
            var button=new Button {Content=text,Style=(Style)Application.Current.Resources["Pill"]};
            string icon=null;
            switch(text){
                case "返回":icon="back";break;
                case "选择位置并导出":case "导出":case "继续导出":icon="export";break;
                case "停止":case "停止导出":icon="stop";break;
                case "取消":icon="cancel";break;
                case "选择胶卷":case "导入图片":icon="photo";break;
                case "保存":case "确定":case "完成":case "清空":case "保留":case "仅保留失败项":icon="ok";break;
            }
            if(icon!=null)button.Content=CameraNavContent(icon,text,primary);
            if(primary) {button.Background=Green;button.Foreground=Brushes.White;}
            if(action!=null)button.Click+=delegate {action();};
            if(key!=null)Buttons[key]=button;
            System.Windows.Automation.AutomationProperties.SetName(button,text);return button;
        }
        void BuildWindowBar(){
            var bar=new Grid {Background=Brush("#EFF0EA")};
            bar.Children.Add(new Border {BorderBrush=Hair,BorderThickness=new Thickness(0,0,0,1),IsHitTestVisible=false});
            var title=Text("FilmFrame",13,Muted,true);title.HorizontalAlignment=HorizontalAlignment.Center;bar.Children.Add(title);
            // The title bar is native draggable / double-clickable through WindowChrome.
            var frameIcon=new System.Windows.Controls.Image {Source=Icon,Width=20,Height=20,Margin=new Thickness(18,0,0,0),HorizontalAlignment=HorizontalAlignment.Left};RenderOptions.SetBitmapScalingMode(frameIcon,BitmapScalingMode.HighQuality);bar.Children.Add(frameIcon);
            var dots=new StackPanel {Orientation=Orientation.Horizontal,HorizontalAlignment=HorizontalAlignment.Right,VerticalAlignment=VerticalAlignment.Center,Margin=new Thickness(0,0,12,0)};
            windowDots=new[]{new WindowDot(0,"关闭",Close),new WindowDot(1,"最小化",delegate{WindowState=WindowState.Minimized;}),new WindowDot(2,"最大化",ToggleMaximize)};
            string[] keys={"window:close","window:minimize","window:maximize"};
            // Keep semantic indices stable; use the Windows left-to-right order.
            foreach(int i in new[]{1,2,0}){dots.Children.Add(windowDots[i]);Buttons[keys[i]]=windowDots[i];}
            WindowChrome.SetIsHitTestVisibleInChrome(dots,true);
            dots.MouseEnter+=delegate{foreach(var dot in windowDots){dot.Reveal=true;dot.InvalidateVisual();}};
            dots.MouseLeave+=delegate{foreach(var dot in windowDots){dot.Reveal=false;dot.InvalidateVisual();}};
            bar.Children.Add(dots);Root.Children.Add(bar);
        }
        void SetDotsActive(bool value){if(windowDots==null)return;foreach(var dot in windowDots){dot.Active=value;dot.InvalidateVisual();}}
        void ToggleMaximize(){WindowState=WindowState==WindowState.Maximized?WindowState.Normal:WindowState.Maximized;}
        void UpdateWindowShape(){
            bool max=WindowState==WindowState.Maximized;double radius=max?0:20;
            windowShell.CornerRadius=new CornerRadius(radius);windowShell.BorderThickness=new Thickness(max?0:1);windowChrome.CornerRadius=new CornerRadius(radius);
            Root.Clip=new RectangleGeometry(new Rect(0,0,Math.Max(0,Root.ActualWidth),Math.Max(0,Root.ActualHeight)),max?0:19,max?0:19);
            if(windowDots!=null){windowDots[2].Restored=!max;windowDots[2].ToolTip=max?"还原":"最大化";System.Windows.Automation.AutomationProperties.SetName(windowDots[2],max?"还原":"最大化");windowDots[2].InvalidateVisual();}
        }
        Border Card(UIElement child) {return new Border {Background=Brushes.White,BorderBrush=Hair,BorderThickness=new Thickness(1),CornerRadius=new CornerRadius(16),Padding=new Thickness(18,16,18,16),Child=child};}
        void BuildHeader() {
            var header=new Grid();header.ColumnDefinitions.Add(new ColumnDefinition());header.ColumnDefinitions.Add(new ColumnDefinition {Width=GridLength.Auto});
            var title=new StackPanel {Orientation=Orientation.Horizontal,VerticalAlignment=VerticalAlignment.Center};
            var back=Pill("返回",ShowHome,false,"editor:back");back.Width=76;back.Height=32;back.MinHeight=32;back.Padding=new Thickness(0);back.FontSize=24;back.Margin=new Thickness(0,0,10,0);title.Children.Add(back);modeTitle=Text("简约边框",21,Ink,true);title.Children.Add(modeTitle);header.Children.Add(title);
            var actions=new StackPanel {Orientation=Orientation.Horizontal,VerticalAlignment=VerticalAlignment.Center};Grid.SetColumn(actions,1);
            Summary=Text("—",11,Muted,false);Status=Text("",12,Muted,false);Status.Margin=new Thickness(0,0,16,0);actions.Children.Add(Status);
            ExportButton=Pill("导出",delegate {if(Busy)StopExport();else ShowExportSettings();},true,"export");ExportButton.Width=104;ExportButton.Height=34;actions.Children.Add(ExportButton);header.Children.Add(actions);editor.Children.Add(header);
        }
        void BuildBody() {
            workspace=new Grid();Grid.SetRow(workspace,1);editor.Children.Add(workspace);
            workspace.RowDefinitions.Add(new RowDefinition());
            workspace.RowDefinitions.Add(new RowDefinition{Height=GridLength.Auto});
            workspace.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(1,GridUnitType.Star)});
            workspace.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(16)});
            workspace.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(1.22,GridUnitType.Star)});
            var left=new Grid();photoWorkspace=left;left.RowDefinitions.Add(new RowDefinition{Height=new GridLength(1,GridUnitType.Star)});left.RowDefinitions.Add(new RowDefinition{Height=new GridLength(22)});left.RowDefinitions.Add(new RowDefinition{Height=new GridLength(88)});
            var previewHost=new Border {Background=Group,BorderBrush=Hair,BorderThickness=new Thickness(1),CornerRadius=new CornerRadius(16),Padding=new Thickness(18)};
            var previewGrid=new Grid{Background=Brushes.Transparent};
            Point? dragStart=null;
            previewGrid.MouseLeftButtonDown+=delegate(object sender,MouseButtonEventArgs e){
                if(Busy||Importing||loadingStamp||Photos.Count<2)return;
                dragStart=e.GetPosition(previewGrid);
                if(!previewGrid.CaptureMouse())dragStart=null;
            };
            previewGrid.MouseLeftButtonUp+=delegate(object sender,MouseButtonEventArgs e){
                if(!dragStart.HasValue)return;
                var delta=e.GetPosition(previewGrid)-dragStart.Value;
                dragStart=null;
                previewGrid.ReleaseMouseCapture();
                if(Math.Abs(delta.X)>=45&&Math.Abs(delta.X)>Math.Abs(delta.Y)*1.3){
                    SelectPhoto(Selected+(delta.X<0?1:-1));
                    e.Handled=true;
                }
            };
            previewGrid.LostMouseCapture+=delegate{dragStart=null;};
            PreviewImage=new LivePreview();previewGrid.Children.Add(PreviewImage);
            cameraChoice=Pill("选择相机",ChooseCamera,false,"preview:choose");
            cameraChoice.Content=CameraNavContent("body","选择相机",false);
            cameraChoice.Background=Brush("#F2FFFFFF");
            cameraChoice.Clip=new RectangleGeometry(new Rect(0,0,124,38),19,19);cameraChoice.Width=124;cameraChoice.Height=38;
            cameraChoice.HorizontalAlignment=HorizontalAlignment.Center;
            cameraChoice.VerticalAlignment=VerticalAlignment.Center;
            cameraChoice.Visibility=Visibility.Collapsed;
            previewGrid.Children.Add(cameraChoice);
            PreviewImage.SizeChanged+=delegate{PositionChoice();};
            emptyPreview=new StackPanel {VerticalAlignment=VerticalAlignment.Center,HorizontalAlignment=HorizontalAlignment.Center};
            var plus=Pill("＋",PickPhotos,false,"empty-add");plus.FontSize=30;plus.Width=66;plus.Height=66;emptyPreview.Children.Add(plus);
            var tip=Text("添加照片",17,Ink,true);tip.HorizontalAlignment=HorizontalAlignment.Center;tip.Margin=new Thickness(0,20,0,0);emptyPreview.Children.Add(tip);
            var hint=Text("或将照片拖到这里",12,Muted,false);hint.HorizontalAlignment=HorizontalAlignment.Center;hint.Margin=new Thickness(0,8,0,0);emptyPreview.Children.Add(hint);previewGrid.Children.Add(emptyPreview);previewHost.Child=previewGrid;left.Children.Add(previewHost);
            Counter=Text("",12,Muted,false);Counter.HorizontalAlignment=HorizontalAlignment.Center;Grid.SetRow(Counter,1);left.Children.Add(Counter);
            ThumbnailRow=new StackPanel{Orientation=Orientation.Horizontal};
            var thumbnailBar=new Grid();thumbnailBar.ColumnDefinitions.Add(new ColumnDefinition());thumbnailBar.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(72)});
            ThumbnailScroll=new ScrollViewer {Content=ThumbnailRow,HorizontalScrollBarVisibility=ScrollBarVisibility.Auto,VerticalScrollBarVisibility=ScrollBarVisibility.Disabled,Padding=new Thickness(0,2,0,3)};thumbnailBar.Children.Add(ThumbnailScroll);
            var sync=DashedTile("⇄","同步",SyncPhotos,false,"sync:all");sync.Margin=new Thickness(6,6,0,0);Grid.SetColumn(sync,1);thumbnailBar.Children.Add(sync);Grid.SetRow(thumbnailBar,2);left.Children.Add(thumbnailBar);workspace.Children.Add(left);
            settingsHost=new Grid{ClipToBounds=true};Grid.SetColumn(settingsHost,2);workspace.Children.Add(settingsHost);ContentArea=settingsHost;
            settingsNavigation=new StackPanel{Orientation=Orientation.Horizontal,HorizontalAlignment=HorizontalAlignment.Right,Margin=new Thickness(0,4,0,6)};
            Grid.SetRow(settingsNavigation,1);Grid.SetColumnSpan(settingsNavigation,3);
            workspace.Children.Add(settingsNavigation);
            BuildSettingsPage("frame");
        }
        ToggleButton SwitchHeader(StackPanel parent,string title,bool value,Action<bool> change,string key) {
            var row=new Grid();row.ColumnDefinitions.Add(new ColumnDefinition());row.ColumnDefinitions.Add(new ColumnDefinition{Width=GridLength.Auto});
            row.Children.Add(Text(title,14,Ink,true));var toggle=new ToggleButton {Style=(Style)Application.Current.Resources["Switch"],IsChecked=value,Tag=key};Grid.SetColumn(toggle,1);System.Windows.Automation.AutomationProperties.SetName(toggle,title);
            toggle.Checked+=delegate {change(true);};toggle.Unchecked+=delegate {change(false);};
            // A horizontal drag works as well as a click. Suppress the release click after a genuine drag.
            Point? start=null;bool dragging=false;
            toggle.PreviewMouseLeftButtonDown+=delegate(object sender,MouseButtonEventArgs e){start=e.GetPosition(toggle);dragging=false;};
            toggle.PreviewMouseMove+=delegate(object sender,MouseEventArgs e) {if(start.HasValue&&e.LeftButton==MouseButtonState.Pressed&&Math.Abs(e.GetPosition(toggle).X-start.Value.X)>8)dragging=true;};
            toggle.PreviewMouseLeftButtonUp+=delegate(object sender,MouseButtonEventArgs e){if(dragging){toggle.IsChecked=e.GetPosition(toggle).X>=toggle.ActualWidth/2;toggle.ReleaseMouseCapture();e.Handled=true;}start=null;dragging=false;};
            row.Children.Add(toggle);parent.Children.Add(row);return toggle;
        }
        StackPanel NewSlider(string label,double min,double max,double value,double multiplier,string key,out Slider slider,out TextBlock text) {
            var panel=new StackPanel();text=Text(label,12,Muted,false);panel.Children.Add(text);
            var row=new Grid {Margin=new Thickness(0,6,0,0)};row.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(30)});row.ColumnDefinitions.Add(new ColumnDefinition());row.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(30)});
            var range=new Slider {Minimum=min,Maximum=max,Value=value,TickFrequency=1,SmallChange=1,LargeChange=10,IsSnapToTickEnabled=true,Style=(Style)Application.Current.Resources["Range"],Tag=key};slider=range;
            System.Windows.Automation.AutomationProperties.SetName(range,label);
            var minus=Pill("−",delegate {range.Value=Math.Max(min,range.Value-1);},false,key+":minus");minus.Padding=new Thickness(0);minus.MinHeight=30;minus.Height=30;minus.FontSize=20;row.Children.Add(minus);
            Grid.SetColumn(range,1);row.Children.Add(range);
            var plus=Pill("＋",delegate {range.Value=Math.Min(max,range.Value+1);},false,key+":plus");plus.Padding=new Thickness(0);plus.MinHeight=30;plus.Height=30;plus.FontSize=18;Grid.SetColumn(plus,2);row.Children.Add(plus);panel.Children.Add(row);
            allSliders.Add(range);
            range.ValueChanged+=delegate {if(initializing)return;SetRange(key,range.Value);if(key=="quality"){UpdateControls();ScheduleRender();}else Changed();};
            return panel;
        }
        static void StyleSegment(Button button){
            button.Padding=new Thickness(6,5,6,5);
            button.MinHeight=30;button.FontSize=12;button.Margin=new Thickness(2);
        }
        Border Segments(string[] labels,List<Button> list,Action<int> action,string prefix) {
            var row=new UniformGrid {Columns=labels.Length};
            for(int i=0;i<labels.Length;i++) {int selected=i;var button=Pill(labels[i],delegate{action(selected);},false,prefix+":"+i);StyleSegment(button);list.Add(button);row.Children.Add(button);}
            var shell=new Border {Background=Group,CornerRadius=new CornerRadius(10),Padding=new Thickness(3),Child=row};return shell;
        }
        void SelectStyle(List<Button> buttons,int selected) {for(int i=0;i<buttons.Count;i++){buttons[i].Background=i==selected?Green:Group;buttons[i].Foreground=i==selected?Brushes.White:Muted;}}
        public void UpdateControls() {RefreshControls();}
        public string OutputFolder {get {return string.IsNullOrWhiteSpace(lastFolder)?Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.MyPictures),"FilmFrame"):lastFolder;}}
        public void Changed() {if(initializing)return;StoreCurrent();revision++;UpdateControls();ScheduleRender();}
        bool IsAdjusting(){return allSliders.Any(x=>x.IsMouseCaptureWithin);}
        void CancelEstimate(){if(estimateCancellation!=null){estimateCancellation.Cancel();estimateCancellation=null;}}
        void UpdatePreviewSettings() {
            var state=Values.Copy();
            state.LongEdge=BatchLongEdge;
            PreviewImage.Update(state);
        }
        void ScheduleRender(){
            CancelEstimate();debounce.Stop();if(Selected>=0&&Selected<Photos.Count&&PreviewImage.PhotoPath==Photos[Selected].Path
                &&(Values.Mode!=CameraFrame.Mode||PreviewImage.ResourceKey==PreviewResourceKey(Photos[Selected].Path,Values)))UpdatePreviewSettings();
            if(Photos.Count>0&&!Busy&&!Importing&&!loadingStamp){Summary.Text=DimensionSummary()+"  ·  …";RequestPreview();debounce.Start();}
        }
        async void RequestPreview(){await EnsurePreview();}
        bool IsCurrentPhoto(string path){return !closed&&Selected>=0&&Selected<Photos.Count&&Photos[Selected].Path==path;}
        public string PreviewResourceKey(string path,Settings s){
            if(s.Mode==CameraFrame.Mode)return path+"|camera|"+s.BodyModel;
            var photo=Photos.FirstOrDefault(p=>p.Path==path);var size=photo==null?new System.Drawing.Size(1080,1080):EditorRenderer.Layout(new System.Drawing.Size(photo.Width,photo.Height),s,1080).Canvas;return path+"|"+s.Mode+"|"+(s.Background==2?size.Width+":"+size.Height+":"+s.FrostBlur:"-")+"|"+(s.WatermarkMode==2?s.StampPath:"");}
        Task EnsurePreview(){
            if(Selected<0||Selected>=Photos.Count||closed)return Task.FromResult(0);
            string path=Photos[Selected].Path,key=PreviewResourceKey(path,Values);
            if(PreviewImage.PhotoPath==path&&PreviewImage.ResourceKey==key){QueueNeighborPreload();return Task.FromResult(0);}
            PreviewResources ready;if(readyPreviews.TryGetValue(path,out ready)&&ready.Key==key){PreviewCacheHits++;ApplyPreview(path,key,ready);return Task.FromResult(0);}
            if(previewTask!=null&&!previewTask.IsCompleted&&previewTaskKey==key)return previewTask;
            previewTaskKey=key;previewTask=PreparePreview(path,key,Values.Copy());return previewTask;
        }
        async Task PreparePreview(string path,string key,Settings state){
            var info=Photos.FirstOrDefault(p=>p.Path==path);await previewGate.WaitAsync();try {
                if(!IsCurrentPhoto(path)||PreviewResourceKey(path,Values)!=key)return;
                var result=await Task.Run(delegate{return BuildPreviewResources(GetPreviewSession(path,info==null?null:info.Metadata),state,key);});
                if(!IsCurrentPhoto(path)||PreviewResourceKey(path,Values)!=key)return;
                RememberPreview(path,result);ApplyPreview(path,key,result);
            }catch(Exception error){if(IsCurrentPhoto(path)){Status.Text="预览暂不可用";Status.ToolTip=error.Message;}}
            finally{previewGate.Release();}
        }
        sealed class PreviewResources {public string Key;public BitmapSource Source,Frost,Stamp;public CameraFrame.Materials Camera;public CameraData Metadata;public Color[] Palette;}
        async void ReleasePreview(){
            preloadGeneration++;if(preloadTimer!=null)preloadTimer.Stop();readyPreviews.Clear();await previewGate.WaitAsync();try{foreach(var session in previewCache.Values)session.Dispose();previewCache.Clear();previewLru.Clear();PreviewCachedPhotos=0;}finally{previewGate.Release();}
        }
        string DimensionSummary(){var size=Selected>=0&&Selected<Photos.Count?EditorRenderer.Layout(new System.Drawing.Size(Photos[Selected].Width,Photos[Selected].Height),Values,BatchLongEdge).Canvas:Renderer.Dimensions(Values.Ratio,BatchLongEdge);return "JPG  ·  "+size.Width+" × "+size.Height;}
        public async Task RenderCurrent() {
            debounce.Stop();await EnsurePreview();UpdatePreviewSettings();await EstimateCurrent();
        }
        async Task EstimateCurrent() {
            if(Selected<0||Selected>=Photos.Count||Busy||closed)return;
            int ticket=revision;string path=Photos[Selected].Path;var settings=Values.Copy();settings.SourcePath=path;settings.LongEdge=BatchLongEdge;settings.Quality=BatchQuality;
            CancelEstimate();var cancellation=new CancellationTokenSource();estimateCancellation=cancellation;var token=cancellation.Token;
            bool entered=false;
            try {
                await renderGate.WaitAsync(token);entered=true;
                if(ticket!=revision||closed||Busy)return;
                var result=await Task.Run(delegate {
                    token.ThrowIfCancellationRequested();Interlocked.Increment(ref EstimateCount);
                    using(var photo=Renderer.Load(path,Math.Max(settings.LongEdge,2160))) {
                        token.ThrowIfCancellationRequested();
                        using(var rendered=Renderer.Render(photo,settings,settings.LongEdge)) {
                            token.ThrowIfCancellationRequested();return Renderer.Jpeg(rendered,settings.Quality).LongLength;
                        }
                    }
                });
                if(ticket!=revision||closed||Busy||token.IsCancellationRequested)return;
                Summary.Text=DimensionSummary()+"  ·  "+Renderer.SizeText(result);
            } catch(OperationCanceledException){}
            catch(Exception error){if(ticket==revision&&!closed){Summary.Text=DimensionSummary()+"  ·  无法计算";Status.ToolTip=error.Message;}}
            finally {if(entered)renderGate.Release();if(estimateCancellation==cancellation)estimateCancellation=null;cancellation.Dispose();}
        }
        void PickPhotos() {
            if(Busy||Importing||loadingStamp)return;
            var dialog=new OpenFileDialog {Title="添加照片",Multiselect=true,Filter="图片|*.jpg;*.jpeg;*.png;*.bmp;*.gif;*.tif;*.tiff;*.webp;*.heic;*.heif|所有文件|*.*"};
            if(dialog.ShowDialog(this)==true)AddFromPicker(dialog.FileNames);
        }
        async void AddFromPicker(string[] paths){await AddPaths(paths);}
        public async Task AddPaths(string[] paths) {
            if(Busy||Importing||loadingStamp)return;preloadGeneration++;Importing=true;revision++;CancelEstimate();debounce.Stop();UpdateControls();RebuildThumbnails();Status.Text="正在添加…";
            var added=new List<Photo>();var failures=new List<string>();var seeds=new List<PreviewSession>();
            var known=new HashSet<string>(Photos.Select(p=>p.Path),StringComparer.OrdinalIgnoreCase);
            try {
                await Task.Run(delegate {
                    foreach(string raw in paths) {
                        try {
                            string path=Path.GetFullPath(raw);if(!known.Add(path))continue;
                            System.Drawing.Size original;using(var image=Renderer.Load(path,1600,out original)){var photo=new Photo {Path=path,Width=original.Width,Height=original.Height,Metadata=CameraData.Read(path)};using(var thumb=new System.Drawing.Bitmap(image,new System.Drawing.Size(Math.Max(1,image.Width*160/Math.Max(image.Width,image.Height)),Math.Max(1,image.Height*160/Math.Max(image.Width,image.Height)))))photo.Thumb=Renderer.ToSource(thumb);added.Add(photo);if(seeds.Count<3)seeds.Add(new PreviewSession(path,image,photo.Metadata));}
                        } catch(Exception ex) {failures.Add(Path.GetFileName(raw)+"："+ex.Message);}
                    }
                });
                if(closed){foreach(var seed in seeds)seed.Dispose();return;}
                await previewGate.WaitAsync();try{foreach(var seed in seeds)PutPreviewSession(seed);}finally{previewGate.Release();}
                if(Photos.Count==0&&added.Count>0&&editorMode==CameraFrame.Mode){
                    var first=Values.Copy();
                    if(first.BodyModel<0)first.BodyModel=CameraFrame.Detect(added[0].Metadata);
                    added[0].Edits[editorMode]=first;
                }
                Photos.AddRange(added);if(Selected<0&&Photos.Count>0){Selected=0;RestoreCurrent();}
            } finally {Importing=false;if(!closed){Status.Text="";UpdateControls();RebuildThumbnails();ScheduleRender();}}
            if(failures.Count>0&&!closed)ShowNotice("部分照片未能添加",added.Count+" 张已添加，"+failures.Count+" 张无法读取。",string.Join("\n",failures.Take(8).ToArray()),null,null);
        }
        public void RebuildThumbnails() {
            ThumbnailRow.Children.Clear();
            foreach(string key in Buttons.Keys.Where(k=>k.StartsWith("remove:")).ToArray())Buttons.Remove(key);
            for(int i=0;i<Photos.Count;i++) {
                int index=i;var photo=Photos[i];var cell=new Grid {Width=66,Height=66,Margin=new Thickness(0,0,4,0)};
                var clip=new Border {CornerRadius=new CornerRadius(10),Clip=new RectangleGeometry(new Rect(0,0,58,58),10,10),Child=new System.Windows.Controls.Image {Source=photo.Thumb,Stretch=Stretch.UniformToFill},Width=58,Height=58};
                var select=new Button {Content=clip,Background=Brushes.Transparent,BorderThickness=new Thickness(0),Padding=new Thickness(0),Cursor=Cursors.Hand,ToolTip=photo.Path,IsEnabled=!Busy&&!Importing&&!loadingStamp};
                select.Template=(ControlTemplate)XamlReader.Parse("<ControlTemplate xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' TargetType='Button'><ContentPresenter HorizontalAlignment='Center' VerticalAlignment='Center'/></ControlTemplate>");
                select.Click+=delegate{SelectPhoto(index);};
                var outline=new Border {CornerRadius=new CornerRadius(12),BorderBrush=i==Selected?Green:Brushes.Transparent,BorderThickness=new Thickness(2),Child=select,Margin=new Thickness(0,4,4,0)};cell.Children.Add(outline);
                var remove=Pill("×",delegate{RemovePhoto(index);},true,"remove:"+i);remove.Width=20;remove.Height=20;remove.MinHeight=20;remove.Padding=new Thickness(0);remove.FontSize=13;remove.VerticalAlignment=VerticalAlignment.Top;remove.HorizontalAlignment=HorizontalAlignment.Right;remove.IsEnabled=!Busy&&!Importing&&!loadingStamp;remove.ToolTip="移除此照片";cell.Children.Add(remove);ThumbnailRow.Children.Add(cell);
            }
            ThumbnailRow.Children.Add(DashedTile("＋","添加",PickPhotos,!Busy&&!Importing&&!loadingStamp,"add"));
            ThumbnailRow.Children.Add(DashedTile("⌫","清空",ShowClear,Photos.Count>0&&!Busy&&!Importing&&!loadingStamp,"clear"));
        }
        Grid DashedTile(string icon,string label,Action action,bool enabled,string key) {
            var grid=new Grid {Width=62,Height=62,Margin=new Thickness(0,4,8,0)};
            var rect=new System.Windows.Shapes.Rectangle {RadiusX=12,RadiusY=12,Stroke=Hair,StrokeThickness=1.5,StrokeDashArray=new DoubleCollection(new[]{3.0,3.0}),Margin=new Thickness(1)};grid.Children.Add(rect);
            var content=new StackPanel {VerticalAlignment=VerticalAlignment.Center,HorizontalAlignment=HorizontalAlignment.Center};var symbol=new System.Windows.Shapes.Path{Data=ActionGeometry(key),Width=21,Height=21,Stroke=Green,StrokeThickness=1.8,Stretch=Stretch.Uniform,Margin=new Thickness(0,0,0,4)};symbol.HorizontalAlignment=HorizontalAlignment.Center;content.Children.Add(symbol);var name=Text(label,10,Muted,false);name.HorizontalAlignment=HorizontalAlignment.Center;content.Children.Add(name);
            var button=Pill("",action,false,key);button.Background=Brushes.Transparent;button.Content=content;button.Padding=new Thickness(0);button.IsEnabled=enabled;grid.Children.Add(button);return grid;
        }
        public void SelectPhoto(int index) {if(Busy||Importing||loadingStamp||index<0||index>=Photos.Count||index==Selected)return;StoreCurrent();int previous=Selected;Selected=index;preloadGeneration++;PreviewImage.NavigationDirection(index>=previous?1:-1);RestoreCurrent();revision++;UpdateControls();RebuildThumbnails();ScheduleRender();}
        public void RemovePhoto(int index) {
            if(Busy||Importing||loadingStamp||index<0||index>=Photos.Count)return;
            StoreCurrent();Photos.RemoveAt(index);if(index<Selected)Selected--;else if(index==Selected)Selected=Math.Min(index,Photos.Count-1);
            RestoreCurrent();revision++;UpdateControls();RebuildThumbnails();ScheduleRender();
        }
        public void ShowClear() {
            if(Photos.Count==0||Busy||Importing)return;
            ShowConfirm("清空已选照片？","只移除当前列表中的照片，原图和已导出的照片会保留。","保留","清空",ClearPhotos);
        }
        public void ClearPhotos() {Photos.Clear();Selected=-1;Values=Settings.Defaults(editorMode);revision++;CancelEstimate();debounce.Stop();UpdateControls();RebuildThumbnails();ReleasePreview();}
        string ChooseFolder() {
            using(var dialog=new System.Windows.Forms.FolderBrowserDialog {Description="选择 FilmFrame 导出文件夹",SelectedPath=OutputFolder,ShowNewFolderButton=true}) {
                if(dialog.ShowDialog(new WindowOwner(new System.Windows.Interop.WindowInteropHelper(this).Handle))==System.Windows.Forms.DialogResult.OK)return dialog.SelectedPath;
                return null;
            }
        }
        public async Task ExportAll(string selectedFolder=null,StackPanel body=null) {
            if(Busy||Importing||loadingStamp||Photos.Count==0)return;
            string folder=selectedFolder??SelectDestination();
            if(string.IsNullOrEmpty(folder))return;
            lastFolder=folder;
            SaveSettings();
            StoreCurrent();
            var batch=Photos.ToArray();
            int longEdge=BatchLongEdge, quality=BatchQuality;
            var states=batch.Select(photo=>{
                var state=StateFor(photo).Copy();
                state.LongEdge=longEdge;
                state.Quality=quality;
                return state;
            }).ToArray();

            Busy=true;
            cancelExport=false;
            revision++;
            CancelEstimate();
            debounce.Stop();
            UpdateControls();
            RebuildThumbnails();
            ExportButton.Content=CameraNavContent("stop","停止",true);
            if(body==null)body=Modal("正在导出","");
            else {
                var dismiss=modalDismiss;
                modalDismiss=null;
                if(dismiss!=null)dismiss();
            }
            exportBody=body;
            body.Children.Clear();
            body.Children.Add(Text("正在导出",21,Ink,true));
            Space(body,14);
            exportStatus=Text("已处理 0 / "+batch.Length+" 张",13,Muted,false);
            body.Children.Add(exportStatus);
            Space(body,10);
            var progress=new ProgressBar{Height=8,Minimum=0,Maximum=batch.Length};
            body.Children.Add(progress);
            exportActions=new StackPanel{Margin=new Thickness(0,20,0,0)};
            body.Children.Add(exportActions);
            ShowExportStopButton();

            var failures=new List<string>();
            var failedPhotos=new List<Photo>();
            int success=0,processed=0;
            string timestamp=DateTime.Now.ToString("yyyyMMdd_HHmmss_fff");
            await renderGate.WaitAsync();
            try {
                for(int i=0;i<batch.Length;i++) {
                    if(exportPause!=null)await exportPause.Task;
                    if(cancelExport)break;
                    int index=i;
                    try {
                        await Task.Run(delegate{
                            Renderer.Export(batch[index].Path,states[index],folder,index+1,timestamp);
                        });
                        success++;
                    } catch(Exception error) {
                        failures.Add(Path.GetFileName(batch[index].Path)+"："+error.Message);
                        failedPhotos.Add(batch[index]);
                    }
                    processed=i+1;
                    progress.Value=processed;
                    exportStatus.Text="已处理 "+processed+" / "+batch.Length+" 张";
                }
                if(exportPause!=null)await exportPause.Task;
            } finally {
                renderGate.Release();
                Busy=false;
                Status.Text="";
                ExportButton.Content=CameraNavContent("export","导出",true);
                exportBody=null;
                exportActions=null;
                exportStatus=null;
            }
            LastExportFolder=folder;
            if(cancelExport) {
                KeepExportPhotos(failedPhotos.Concat(batch.Skip(processed)));
            } else {
                UpdateControls();
                RebuildThumbnails();
                ScheduleRender();
            }
            string title=cancelExport?"已停止导出":failures.Count==0?"导出完成":"部分照片未能导出";
            string subtitle=success+" 张照片已保存"+(failures.Count>0?"，"+failures.Count+" 张失败":"");
            if(cancelExport)subtitle+="。列表已保留未处理和失败的照片。";
            string details="长边 "+longEdge+" px   ·   JPG 质量 "+quality+"\n"+folder;
            if(failures.Count>0)details+="\n\n"+string.Join("\n",failures.Take(8).ToArray());
            ShowNotice(title,subtitle,details,"打开文件夹",delegate{OpenFolder(folder);},body);
            if(!cancelExport&&failedPhotos.Count>0) {
                var keep=Pill("仅保留失败项",delegate{
                    HideModal();
                    KeepExportPhotos(failedPhotos);
                },false,"export:keep-failed");
                keep.Margin=new Thickness(0,8,0,0);
                body.Children.Add(keep);
            }
        }
        void KeepExportPhotos(IEnumerable<Photo> remaining) {
            var photos=remaining.ToArray();
            Photos.Clear();
            Photos.AddRange(photos);
            Selected=Photos.Count==0?-1:0;
            RestoreCurrent();
            preloadGeneration++;
            revision++;
            UpdateControls();
            RebuildThumbnails();
            ScheduleRender();
        }
        void ShowExportStopButton() {
            exportActions.Children.Clear();
            var stop=Pill("停止导出",StopExport,false,"export:stop");
            stop.Height=40;
            exportActions.Children.Add(stop);
            stop.Focus();
        }
        void StopExport(){
            if(exportBody==null||exportPause!=null||cancelExport)return;
            var decision=new TaskCompletionSource<bool>();
            exportPause=decision;
            exportActions.Children.Clear();
            exportActions.Children.Add(Text("停止导出？已保存的照片会保留。",13,Muted,false));
            var row=new UniformGrid{Columns=2,Margin=new Thickness(0,12,0,0)};
            var resume=Pill("继续导出",delegate{
                exportPause=null;
                ShowExportStopButton();
                decision.TrySetResult(false);
            },false,"modal:cancel");
            var stop=Pill("停止",delegate{
                cancelExport=true;
                ExportButton.IsEnabled=false;
                exportPause=null;
                exportActions.Children.Clear();
                exportActions.Children.Add(Text("正在停止…",13,Muted,false));
                decision.TrySetResult(true);
            },true,"modal:confirm");
            resume.Height=stop.Height=40;
            resume.Margin=new Thickness(0,0,6,0);
            stop.Margin=new Thickness(6,0,0,0);
            row.Children.Add(resume);
            row.Children.Add(stop);
            exportActions.Children.Add(row);
            resume.Focus();
        }
        public void HideModal(){var dismissed=modalDismiss;modalDismiss=null;ModalLayer.Visibility=Visibility.Collapsed;ModalLayer.Children.Clear();editor.IsEnabled=true;homeLayer.IsEnabled=true;if(dismissed!=null)dismissed();}
        StackPanel Modal(string title,string message) {
            modalDismiss=null;
            ModalLayer.Children.Clear();editor.IsEnabled=false;homeLayer.IsEnabled=false;ModalLayer.Visibility=Visibility.Visible;
            var body=new StackPanel();var heading=Text(title,21,Ink,true);heading.Margin=new Thickness(0,0,0,12);body.Children.Add(heading);
            var text=Text(message,13,Muted,false);text.TextWrapping=TextWrapping.Wrap;text.LineHeight=22;body.Children.Add(text);
            var border=new Border {Width=440,CornerRadius=new CornerRadius(20),Background=Brushes.White,BorderBrush=Hair,BorderThickness=new Thickness(1),Padding=new Thickness(26),HorizontalAlignment=HorizontalAlignment.Center,VerticalAlignment=VerticalAlignment.Center,Child=body};ModalLayer.Children.Add(border);var motion=new TranslateTransform();border.RenderTransform=motion;motion.BeginAnimation(TranslateTransform.YProperty,new DoubleAnimation(12,0,TimeSpan.FromMilliseconds(160)){EasingFunction=new CubicEase{EasingMode=EasingMode.EaseOut}});border.BeginAnimation(OpacityProperty,new DoubleAnimation(0,1,TimeSpan.FromMilliseconds(140)));return body;
        }
        public void ShowConfirm(string title,string message,string cancel,string confirm,Action action,Action onCancel=null) {
            var body=Modal(title,message);modalDismiss=onCancel;var row=new UniformGrid {Columns=2,Margin=new Thickness(0,20,0,0)};
            var left=Pill(cancel,HideModal,false,"modal:cancel");left.Height=40;left.Margin=new Thickness(0,0,6,0);
            var right=Pill(confirm,delegate{modalDismiss=null;HideModal();action();},true,"modal:confirm");right.Height=40;right.Margin=new Thickness(6,0,0,0);row.Children.Add(left);row.Children.Add(right);body.Children.Add(row);left.Focus();
        }
        public void ShowNotice(string title,string message,string details,string alternate,Action extra,StackPanel existingBody=null) {
            var body=existingBody??Modal(title,message);
            if(existingBody!=null){
                body.Children.Clear();
                var heading=Text(title,21,Ink,true);
                heading.Margin=new Thickness(0,0,0,12);
                body.Children.Add(heading);
                var description=Text(message,13,Muted,false);
                description.TextWrapping=TextWrapping.Wrap;
                body.Children.Add(description);
            }
            if(!string.IsNullOrEmpty(details)) {
                var text=Text(details,12,Muted,false);text.TextWrapping=TextWrapping.Wrap;
                var scroll=new ScrollViewer {Content=text,MaxHeight=160,VerticalScrollBarVisibility=ScrollBarVisibility.Auto};
                body.Children.Add(new Border {Background=Group,CornerRadius=new CornerRadius(10),Padding=new Thickness(16),Margin=new Thickness(0,20,0,0),Child=scroll});
            }
            var row=new UniformGrid {Columns=extra==null?1:2,Margin=new Thickness(0,20,0,0)};
            if(extra!=null){var other=Pill(alternate,delegate{extra();},false,"modal:extra");other.Height=40;other.Margin=new Thickness(0,0,6,0);row.Children.Add(other);}
            var done=Pill("完成",HideModal,true,"modal:done");done.Height=40;done.Margin=extra==null?new Thickness(0):new Thickness(6,0,0,0);row.Children.Add(done);body.Children.Add(row);done.Focus();
        }
        void OpenFolder(string folder){try{Process.Start(new ProcessStartInfo {FileName=folder,UseShellExecute=true});}catch(Exception error){Status.Text="无法打开文件夹";Status.ToolTip=error.Message;}}
        sealed class WindowOwner:System.Windows.Forms.IWin32Window {public IntPtr Handle {get;private set;}public WindowOwner(IntPtr handle){Handle=handle;}}
        void OnKey(object sender,KeyEventArgs e) {
            if(splash!=null&&splash.Visibility==Visibility.Visible)return;
            if(Busy){if(e.Key==Key.Escape){StopExport();e.Handled=true;}return;}
            if(ModalLayer.Visibility==Visibility.Visible) {if(e.Key==Key.Escape){HideModal();e.Handled=true;}return;}
            if(Importing)return;
            var picker=Keyboard.FocusedElement as ComboBox;
            if(picker!=null&&(picker.IsDropDownOpen||e.Key==Key.Left||e.Key==Key.Right||e.Key==Key.Delete))return;
            if(e.Key==Key.Escape){
                if(panelExpanded&&!HomeVisible){panelExpanded=false;BuildSettingsPage(currentSection);Buttons["section:"+currentSection].Focus();}
                else ShowHome();
                e.Handled=true;
                return;
            }
            if(Keyboard.FocusedElement is TextBox)return;
            bool ctrl=(Keyboard.Modifiers&ModifierKeys.Control)!=0;
            if(ctrl&&e.Key==Key.O){PickPhotos();e.Handled=true;}
            else if(ctrl&&e.Key==Key.E){ExportFromKey();e.Handled=true;}
            else if(e.Key==Key.Delete&&((Keyboard.Modifiers&ModifierKeys.Shift)!=0)){ShowClear();e.Handled=true;}
            else if(e.Key==Key.Delete){RemovePhoto(Selected);e.Handled=true;}
            else if(e.Key==Key.Left){SelectPhoto(Selected-1);e.Handled=true;}
            else if(e.Key==Key.Right){SelectPhoto(Selected+1);e.Handled=true;}
        }
        void ExportFromKey(){ShowExportSettings();}
        void OnClosing(object sender,CancelEventArgs e) {
            if(Busy){e.Cancel=true;StopExport();return;}
            if(Importing||loadingStamp){e.Cancel=true;Status.Text="添加完成后即可关闭";return;}
            closed=true;revision++;CancelEstimate();debounce.Stop();saveTimer.Stop();SaveSettings();ReleasePreview();
        }
        Settings LoadSettings() {
            try {var path=Path.Combine(Program.DataFolder,"settings.xml");if(File.Exists(path))using(var reader=File.OpenRead(path))return (Settings)settingsSerializer.Deserialize(reader);}catch{}
            return new Settings();
        }
        public void SaveSettings() {
            try {string path=Path.Combine(Program.DataFolder,"settings.xml"),tmp=path+"."+Process.GetCurrentProcess().Id+".tmp";using(var file=File.Create(tmp))settingsSerializer.Serialize(file,new Settings {OutputFolder=lastFolder});if(File.Exists(path))File.Replace(tmp,path,null);else File.Move(tmp,path);PreferencesWriteCount++;}catch{}
        }
        public void ShowSplash() {
            splash=new Grid {Background=Cream,IsHitTestVisible=true};Grid.SetRowSpan(splash,2);Root.Children.Add(splash);editor.IsEnabled=false;
            var canvas=new Canvas();splash.Children.Add(canvas);var title=Text("FilmFrame",38,Green,true);var version=Text("v1.3.1_win",13,Muted,false);canvas.Children.Add(title);canvas.Children.Add(version);
            Action place=delegate {title.Measure(new Size(double.PositiveInfinity,double.PositiveInfinity));version.Measure(new Size(double.PositiveInfinity,double.PositiveInfinity));Canvas.SetLeft(title,(Root.ActualWidth-title.DesiredSize.Width)/2);Canvas.SetTop(title,Root.ActualHeight*.4-title.DesiredSize.Height/2);Canvas.SetLeft(version,(Root.ActualWidth-version.DesiredSize.Width)/2);Canvas.SetTop(version,Root.ActualHeight*.75-version.DesiredSize.Height/2);};
            splash.SizeChanged+=delegate{place();};place();
            var animation=new DoubleAnimationUsingKeyFrames {Duration=TimeSpan.FromSeconds(1)};
            animation.KeyFrames.Add(new LinearDoubleKeyFrame(0,KeyTime.FromTimeSpan(TimeSpan.Zero)));animation.KeyFrames.Add(new LinearDoubleKeyFrame(1,KeyTime.FromTimeSpan(TimeSpan.FromMilliseconds(180))));animation.KeyFrames.Add(new LinearDoubleKeyFrame(1,KeyTime.FromTimeSpan(TimeSpan.FromMilliseconds(800))));animation.KeyFrames.Add(new LinearDoubleKeyFrame(0,KeyTime.FromTimeSpan(TimeSpan.FromSeconds(1))));
            animation.Completed+=delegate{splash.Visibility=Visibility.Collapsed;Root.Children.Remove(splash);editor.IsEnabled=true;};splash.BeginAnimation(UIElement.OpacityProperty,animation);
        }
    }
}



