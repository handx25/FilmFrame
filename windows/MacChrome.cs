using System;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Shell;
using System.Windows.Interop;
using System.Runtime.InteropServices;

namespace FilmFrame {
    public static class MacWindowBounds {
        [StructLayout(LayoutKind.Sequential)]struct PointI {public int X,Y;}
        [StructLayout(LayoutKind.Sequential)]struct RectI {public int Left,Top,Right,Bottom;}
        [StructLayout(LayoutKind.Sequential)]struct MonitorInfo {public int Size;public RectI Monitor,Work;public uint Flags;}
        [StructLayout(LayoutKind.Sequential)]struct MinMaxInfo {public PointI Reserved,MaxSize,MaxPosition,MinTrack,MaxTrack;}
        [DllImport("user32.dll")]static extern IntPtr MonitorFromWindow(IntPtr hwnd,uint flags);
        [DllImport("user32.dll",CharSet=CharSet.Auto)]static extern bool GetMonitorInfo(IntPtr monitor,ref MonitorInfo info);
        public static IntPtr Hook(IntPtr hwnd,int message,IntPtr wParam,IntPtr lParam,ref bool handled){
            if(message==0x24) {
                var info=new MonitorInfo {Size=Marshal.SizeOf(typeof(MonitorInfo))};
                if(GetMonitorInfo(MonitorFromWindow(hwnd,2),ref info)) {
                    var limits=(MinMaxInfo)Marshal.PtrToStructure(lParam,typeof(MinMaxInfo));
                    limits.MaxPosition.X=info.Work.Left-info.Monitor.Left;limits.MaxPosition.Y=info.Work.Top-info.Monitor.Top;
                    limits.MaxSize.X=info.Work.Right-info.Work.Left;limits.MaxSize.Y=info.Work.Bottom-info.Work.Top;
                    var source=HwndSource.FromHwnd(hwnd);var window=source==null?null:source.RootVisual as Window;
                    if(window!=null&&source.CompositionTarget!=null){var dpi=source.CompositionTarget.TransformToDevice;limits.MinTrack.X=Math.Max(limits.MinTrack.X,(int)Math.Ceiling(window.MinWidth*dpi.M11));limits.MinTrack.Y=Math.Max(limits.MinTrack.Y,(int)Math.Ceiling(window.MinHeight*dpi.M22));}
                    Marshal.StructureToPtr(limits,lParam,false);handled=true;
                }
            }
            return IntPtr.Zero;
        }
    }
    // Real WPF button semantics, with a 28x32 hit area around each 14px circle.
    // No transparent layered window: the existing accelerated preview stays on
    // the normal WPF / DWM composition path.
    public sealed class WindowDot:Button {
        public readonly int Kind;
        public bool Reveal,Active=true,Restored=true;
        readonly Brush fill,edge,mark;
        public WindowDot(int kind,string label,Action action) {
            Kind=kind;Width=28;Height=32;Cursor=Cursors.Hand;ToolTip=label;
            Background=Brushes.Transparent;BorderThickness=new Thickness(0);FocusVisualStyle=null;
            fill=MainWindow.Brush(kind==0?"#FF5F57":kind==1?"#FEBC2E":"#28C840");
            edge=MainWindow.Brush(kind==0?"#E14740":kind==1?"#DF9A18":"#18A82C");
            mark=MainWindow.Brush(kind==0?"#64170F":kind==1?"#755013":"#075414");
            var factory=new FrameworkElementFactory(typeof(Grid));factory.SetValue(Grid.BackgroundProperty,Brushes.Transparent);
            Template=new ControlTemplate(typeof(Button)){VisualTree=factory};
            Click+=delegate{action();};
            IsKeyboardFocusedChanged+=delegate{InvalidateVisual();};IsPressedChangedHandler();
            System.Windows.Automation.AutomationProperties.SetName(this,label);
            WindowChrome.SetIsHitTestVisibleInChrome(this,true);
        }
        void IsPressedChangedHandler(){MouseEnter+=delegate{InvalidateVisual();};MouseLeave+=delegate{InvalidateVisual();};}
        protected override void OnRender(DrawingContext dc) {
            base.OnRender(dc);var center=new Point(ActualWidth/2,ActualHeight/2);
            Brush background=Active?fill:MainWindow.Brush("#D8DAD3"),outline=Active?edge:MainWindow.Brush("#C8CCC3");
            dc.DrawEllipse(background,new Pen(outline,.7),center,6.5,6.5);
            if(IsKeyboardFocused)dc.DrawEllipse(null,new Pen(MainWindow.Green,1),center,9.5,9.5);
            if(!(Reveal||IsMouseOver||IsKeyboardFocused))return;
            var pen=new Pen(mark,1.15){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round};
            double x=center.X,y=center.Y;
            if(Kind==0){dc.DrawLine(pen,new Point(x-2.6,y-2.6),new Point(x+2.6,y+2.6));dc.DrawLine(pen,new Point(x+2.6,y-2.6),new Point(x-2.6,y+2.6));}
            else if(Kind==1)dc.DrawLine(pen,new Point(x-3,y),new Point(x+3,y));
            else if(Restored){dc.DrawLine(pen,new Point(x-3,y),new Point(x+3,y));dc.DrawLine(pen,new Point(x,y-3),new Point(x,y+3));}
            else {dc.DrawLine(pen,new Point(x-2.7,y-1),new Point(x+1,y-1));dc.DrawLine(pen,new Point(x+1,y-1),new Point(x+1,y+2.7));dc.DrawLine(pen,new Point(x-1,y-2.7),new Point(x-1,y+1));dc.DrawLine(pen,new Point(x-1,y+1),new Point(x+2.7,y+1));}
        }
    }
}
