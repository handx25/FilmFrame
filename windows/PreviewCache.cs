using System;
using System.Linq;
using System.Collections.Generic;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Media;
using System.Windows.Threading;
namespace FilmFrame {
    public partial class MainWindow {
        readonly Dictionary<string,PreviewSession> previewCache=new Dictionary<string,PreviewSession>(StringComparer.OrdinalIgnoreCase);
        readonly LinkedList<string> previewLru=new LinkedList<string>();
        readonly Dictionary<string,PreviewResources> readyPreviews=new Dictionary<string,PreviewResources>(StringComparer.OrdinalIgnoreCase);
        DispatcherTimer preloadTimer;int preloadGeneration;bool preloadRunning;
        public int PreviewCachedPhotos,PreviewCacheHits,PreloadCount;
        PreviewSession GetPreviewSession(string path,CameraData metadata){PreviewSession session;if(!previewCache.TryGetValue(path,out session)){session=new PreviewSession(path,metadata);Interlocked.Increment(ref PreviewDecodeCount);PutPreviewSession(session);}previewLru.Remove(path);previewLru.AddFirst(path);return session;}
        void PutPreviewSession(PreviewSession session){PreviewSession old;if(previewCache.TryGetValue(session.Path,out old)){session.Dispose();previewLru.Remove(old.Path);previewLru.AddFirst(old.Path);return;}previewCache[session.Path]=session;previewLru.AddFirst(session.Path);while(previewCache.Count>3){string last=previewLru.Last.Value;previewLru.RemoveLast();previewCache[last].Dispose();previewCache.Remove(last);}PreviewCachedPhotos=previewCache.Count;}
        PreviewResources BuildPreviewResources(PreviewSession session,Settings state,string key){return new PreviewResources{Key=key,Source=session.Source,Frost=session.Frost(state),Stamp=session.Stamp(state),Camera=state.Mode==CameraFrame.Mode?CameraFrame.Load(state,true,1080):null,Metadata=session.Metadata,Palette=state.Mode==2?session.Palette:new[]{Colors.Gray}};}
        void RememberPreview(string path,PreviewResources result){readyPreviews[path]=result;if(readyPreviews.Count>3){string remove=readyPreviews.Keys.FirstOrDefault(p=>p!=path&&(Selected<0||p!=Photos[Selected].Path));if(remove!=null)readyPreviews.Remove(remove);}}
        void ApplyPreview(string path,string key,PreviewResources result){PreviewImage.SetPhoto(path,result.Source);PreviewImage.SetResources(key,result.Frost,result.Stamp,result.Metadata,result.Palette,result.Camera);UpdatePreviewSettings();QueueNeighborPreload();}
        void QueueNeighborPreload(){if(closed||Selected<0||Selected>=Photos.Count||Busy||Importing||HomeVisible)return;if(preloadTimer==null){preloadTimer=new DispatcherTimer(DispatcherPriority.Background){Interval=TimeSpan.FromMilliseconds(180)};preloadTimer.Tick+=async delegate{preloadTimer.Stop();await PreloadNeighbors();};}preloadTimer.Stop();preloadTimer.Start();}
        public async Task PreloadNeighbors(){
            if(preloadRunning||closed||Busy||Importing||Selected<0||Selected>=Photos.Count)return;preloadRunning=true;
            int ticket=preloadGeneration;string active=Photos[Selected].Path;var neighbors=new[]{Selected+1,Selected-1}.Where(i=>i>=0&&i<Photos.Count).Select(i=>new {Photo=Photos[i],State=StateFor(Photos[i]).Copy()}).ToArray();
            try{foreach(var item in neighbors){if(ticket!=preloadGeneration||!IsCurrentPhoto(active)||Busy||closed)break;var state=item.State;state.SourcePath=item.Photo.Path;state.SourceWidth=item.Photo.Width;state.SourceHeight=item.Photo.Height;string key=PreviewResourceKey(item.Photo.Path,state);PreviewResources ready;if(readyPreviews.TryGetValue(item.Photo.Path,out ready)&&ready.Key==key)continue;
                await previewGate.WaitAsync();try{if(ticket!=preloadGeneration||closed)break;var result=await Task.Run(delegate{PreviewSession current;if(previewCache.TryGetValue(active,out current)){previewLru.Remove(active);previewLru.AddFirst(active);}return BuildPreviewResources(GetPreviewSession(item.Photo.Path,item.Photo.Metadata),state,key);});if(ticket!=preloadGeneration||closed)break;RememberPreview(item.Photo.Path,result);PreloadCount++;}catch(Exception){/* A failed speculative read never replaces the active preview. */}finally{previewGate.Release();}
            }}finally{preloadRunning=false;}
        }
    }
}
