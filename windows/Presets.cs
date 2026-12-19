using System;
using System.IO;
using System.Linq;
using System.Collections.Generic;
using System.Xml.Serialization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;

namespace FilmFrame {
    public class NamedPreset {public string Name="";public int Kind;public Settings Values=new Settings();}
    public sealed class PresetStore {
        string folder,path;readonly XmlSerializer serializer=new XmlSerializer(typeof(List<NamedPreset>));
        public List<NamedPreset> Items=new List<NamedPreset>();
        public PresetStore(string root){folder=Path.Combine(root,"presets-win");path=Path.Combine(folder,"presets.xml");if(File.Exists(path))using(var file=File.OpenRead(path)){try{Items=(List<NamedPreset>)serializer.Deserialize(file);}catch{Items=new List<NamedPreset>();}}}
        public void Save(string name,int kind,Settings values){name=(name??"").Trim();if(name.Length==0)throw new ArgumentException("请输入名称");Directory.CreateDirectory(folder);var copy=values.Copy();
            if(kind==0){if(copy.WatermarkMode!=2||!File.Exists(copy.StampPath))throw new IOException("请先导入图片水印");string image=Path.Combine(folder,Guid.NewGuid().ToString("N")+".png");File.Copy(copy.StampPath,image);copy.StampPath=image;}
            var next=Items.Where(p=>p.Kind!=kind||p.Name!=name||(kind==0&&p.Values.WatermarkMode!=2)).ToList();next.Add(new NamedPreset{Name=name,Kind=kind,Values=copy});Write(next);Items=next;
        }
        public void Delete(NamedPreset preset){var next=Items.Where(x=>x!=preset).ToList();Write(next);Items=next;}
        void Write(List<NamedPreset> items){Directory.CreateDirectory(folder);string temp=path+"."+Guid.NewGuid().ToString("N")+".tmp";using(var file=File.Create(temp))serializer.Serialize(file,items);if(File.Exists(path))File.Replace(temp,path,null);else File.Move(temp,path);}
        public static void Apply(Settings target,NamedPreset preset){var s=preset.Values;if(preset.Kind==2){target.ColorTitle=s.ColorTitle;target.ColorCamera=s.ColorCamera;target.ColorDate=s.ColorDate;target.FilmName=s.FilmName;return;}
            if(s.WatermarkMode!=2)return;target.WatermarkMode=s.WatermarkMode;target.WatermarkPosition=target.Mode==1?6+s.WatermarkPosition%3:s.WatermarkPosition;target.WatermarkSize=s.WatermarkSize;target.WatermarkOpacity=s.WatermarkOpacity;target.WatermarkX=s.WatermarkX;target.WatermarkY=s.WatermarkY;target.WatermarkMargin=s.WatermarkMargin;target.StampPath=s.StampPath;
        }
    }
    public partial class MainWindow {
        void BuildPresetControls(StackPanel panel,int kind){
            var list=new WrapPanel{Margin=new Thickness(0,0,0,12)};panel.Children.Add(list);
            var save=Pill("＋ 保存预设",delegate{ShowPresetName(kind);},false,"preset:save");save.FontSize=12;save.Margin=new Thickness(0,0,6,6);list.Children.Add(save);
            if(presets==null)return;
            foreach(var item in presets.Items.Where(x=>x.Kind==kind&&(kind!=0||x.Values.WatermarkMode==2))){
                var preset=item;var button=Pill(item.Name,delegate{ApplyPreset(preset);},false,"preset:apply:"+item.Name);button.FontSize=12;button.Margin=new Thickness(0,0,6,6);
                button.PreviewMouseRightButtonUp+=delegate(object sender,System.Windows.Input.MouseButtonEventArgs e){e.Handled=true;ConfirmDeletePreset(preset);};button.ToolTip="点击应用，右键删除";list.Children.Add(button);
            }
        }
        void ShowPresetName(int kind){if(Busy||loadingStamp)return;if(kind==0&&(Values.WatermarkMode!=2||!File.Exists(Values.StampPath))){ShowNotice("请先导入图片水印","",null,null,null);return;}
            var body=Modal("保存水印预设","");var input=Input(body,"预设 "+(presets.Items.Count(x=>x.Kind==kind&&(kind!=0||x.Values.WatermarkMode==2))+1),"preset:name",v=>{},"",24);var row=new UniformGrid{Columns=2,Margin=new Thickness(0,20,0,0)};var cancel=Pill("取消",HideModal,false,"modal:cancel");cancel.Height=40;cancel.Margin=new Thickness(0,0,6,0);row.Children.Add(cancel);
            var save=Pill("保存",delegate{if(input.Text.Trim().Length==0){input.Focus();return;}try{SavePreset(input.Text,kind);HideModal();BuildSettingsPage(currentSection);}catch(Exception error){Status.Text="无法保存预设";Status.ToolTip=error.Message;}},true,"preset:confirm");save.Height=40;save.Margin=new Thickness(6,0,0,0);row.Children.Add(save);body.Children.Add(row);input.SelectAll();input.Focus();
        }
        public void SavePreset(string name,int kind){presets.Save(name,kind,Values);}
        public void ApplyPreset(NamedPreset preset){if(Busy||loadingStamp)return;PresetStore.Apply(Values,preset);StoreCurrent();BuildSettingsPage(currentSection);Changed();}
        void ConfirmDeletePreset(NamedPreset preset){ShowConfirm("删除预设？",preset.Name,"保留","删除",delegate{presets.Delete(preset);BuildSettingsPage(currentSection);});}
    }
}
