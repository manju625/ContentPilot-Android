package com.stickmanlab.contentpilot;

import android.app.Activity;
import android.app.DownloadManager;
import android.os.Bundle;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.DocumentsContract;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public class MainActivity extends Activity {
    static final int PICK_ZIP=41;
    static final String SKILL="skill.v4.zip";
    LinearLayout page;
    TextView status;
    boolean importSelectedZip=false;

    int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle b){super.onCreate(b);home();}

    void home(){
        ScrollView sc=new ScrollView(this);
        page=new LinearLayout(this); page.setOrientation(1); page.setPadding(dp(20),dp(26),dp(20),dp(28));
        page.setBackgroundColor(Color.rgb(246,243,251)); sc.addView(page);
        TextView title=txt("ContentPilot",30,true,0xff261e35); page.addView(title);
        TextView sub=txt("Your Shorts content workspace",15,false,0xff766d82);
        page.addView(sub,params( -1,-2,0,0,0,dp(22)));
        action("ZIP Files Reader","Open a ZIP and copy title, description and hashtags",v->pickZip());
        action("ZIP Manager","Save, browse, open, share and remove ZIPs from your in-app library",v->zipManager());
        action("Upload","Open YouTube Studio",v->openApp("com.google.android.apps.youtube.creator","https://studio.youtube.com/"));
        action("Generate","Open Gemini",v->openApp("com.google.android.apps.bard","https://gemini.google.com/"));
        TextView sh=txt("Skill File",22,true,0xff261e35); page.addView(sh,params(-1,-2,0,dp(18),0,dp(8)));
        page.addView(txt("AI YouTube Shorts Skill — v4",17,true,0xff342b43));
        TextView desc=txt("Story planning, cinematic camera grammar, character consistency, coordinated movement and quality checks.",14,false,0xff766d82);
        page.addView(desc,params(-1,-2,0,dp(5),0,0));
        status=txt("",14,true,0xff477b52); page.addView(status,params(-1,-2,0,dp(12),0,dp(4)));
        action("Download Skill to Device","Save skill.v4.zip in Downloads/ContentPilot",v->downloadSkill());
        action("Open Downloads","Open the device Downloads screen",v->startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)));
        refreshStatus(); setContentView(sc);
    }
    LinearLayout.LayoutParams params(int w,int h,int l,int t,int r,int b){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);p.setMargins(l,t,r,b);return p;
    }
    TextView txt(String s,int size,boolean bold,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    interface Act{void go(android.view.View v);}
    void action(String name,String hint,Act a){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(14),dp(10),dp(14),dp(10));
        card.setBackgroundColor(Color.WHITE);card.setElevation(dp(2));
        page.addView(card,params(-1,-2,0,0,0,dp(12)));
        Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextSize(16);b.setOnClickListener(a::go);card.addView(b);
        TextView h=txt(hint,12,false,0xff766d82);h.setGravity(Gravity.CENTER);card.addView(h);
    }
    void pickZip(){ importSelectedZip=false; launchZipPicker(); }
    void pickZipForImport(){ importSelectedZip=true; launchZipPicker(); }
    void launchZipPicker(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/zip","application/x-zip-compressed","application/octet-stream"});
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);startActivityForResult(i,PICK_ZIP);
    }
    @Override protected void onActivityResult(int r,int c,Intent d){
        super.onActivityResult(r,c,d);
        if(r==PICK_ZIP&&c==RESULT_OK&&d!=null&&d.getData()!=null){
            Uri u=d.getData();
            try{
                int flags=d.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                getContentResolver().takePersistableUriPermission(u,flags);
            }catch(Exception ignored){}
            if(importSelectedZip){
                new android.app.AlertDialog.Builder(this)
                    .setTitle("Extract and remove ZIP?")
                    .setMessage("ContentPilot will extract all files into its saved library first. After successful extraction, it will try to permanently delete the original ZIP. Continue?")
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("Extract ZIP",(dialog,which)->extractAndImport(u))
                    .show();
            }else{
                readZip(u);
            }
        }
    }

    File extractedRoot(){
        File f=new File(getFilesDir(),"saved_extracted_zips");
        if(!f.exists())f.mkdirs();
        return f;
    }
    String safeFolderName(String name){
        String n=name==null?"Imported_ZIP":name.replaceAll("\\.[Zz][Ii][Pp]$","");
        n=n.replaceAll("[^A-Za-z0-9._-]","_");
        if(n.length()==0)n="Imported_ZIP";
        return n;
    }
    void extractAndImport(Uri uri){
        String archiveName=uri.getLastPathSegment();
        String folderName=safeFolderName(archiveName)+"_"+System.currentTimeMillis();
        File destination=new File(extractedRoot(),folderName);
        int entries=0; long total=0;
        try{
            if(!destination.mkdirs())throw new IOException("Could not create saved folder.");
            try(InputStream raw=getContentResolver().openInputStream(uri);
                ZipInputStream zis=new ZipInputStream(new BufferedInputStream(raw))){
                if(zis==null)throw new IOException("Could not open ZIP.");
                ZipEntry e;
                byte[] buf=new byte[8192];
                while((e=zis.getNextEntry())!=null){
                    entries++;
                    if(entries>3000)throw new IOException("ZIP has too many files (limit 3000).");
                    String entryName=e.getName().replace('\\','/');                 
                    if(entryName.startsWith("/")||entryName.contains("../")||entryName.equals("..")||entryName.contains(":"))
                        throw new IOException("Unsafe path found in ZIP. Import stopped.");
                    File outFile=new File(destination,entryName);
                    String rootPath=destination.getCanonicalPath()+File.separator;
                    if(!outFile.getCanonicalPath().startsWith(rootPath))throw new IOException("Unsafe ZIP path.");
                    if(e.isDirectory()){if(!outFile.exists()&&!outFile.mkdirs())throw new IOException("Could not create folder.");continue;}
                    File parent=outFile.getParentFile();
                    if(parent!=null&&!parent.exists()&&!parent.mkdirs())throw new IOException("Could not create folder.");
                    try(FileOutputStream out=new FileOutputStream(outFile)){
                        int n;while((n=zis.read(buf))>0){
                            total+=n;
                            if(total>500L*1024L*1024L)throw new IOException("Extracted data exceeds 500 MB limit.");
                            out.write(buf,0,n);
                        }
                    }
                }
            }
            if(entries==0)throw new IOException("This ZIP is empty.");
            Set<String> saved=new LinkedHashSet<>(getPreferences(MODE_PRIVATE).getStringSet("extracted_library",new HashSet<>()));
            saved.add(folderName);
            getPreferences(MODE_PRIVATE).edit().putStringSet("extracted_library",saved).apply();

            boolean deleted=false;
            try{deleted=DocumentsContract.deleteDocument(getContentResolver(),uri);}catch(Exception ignored){}
            String message="Extracted "+entries+" entries. Saved in ContentPilot.";
            if(deleted)message+=" Original ZIP permanently deleted.";
            else message+=" Original ZIP could not be deleted by its file provider; please delete it manually if desired.";
            Toast.makeText(this,message,Toast.LENGTH_LONG).show();
            zipManager();
        }catch(Exception ex){
            deleteTree(destination);
            Toast.makeText(this,"Import failed: "+ex.getMessage()+" Original ZIP was not intentionally deleted.",Toast.LENGTH_LONG).show();
        }
    }
    void deleteTree(File f){
        if(f==null||!f.exists())return;
        if(f.isDirectory()){File[] children=f.listFiles();if(children!=null)for(File child:children)deleteTree(child);}
        f.delete();
    }
    Map<String,Map<String,String>> readExtractedMetadata(File root){
        Map<String,Map<String,String>> videos=new LinkedHashMap<>();
        collectMetadata(root,root,videos);
        return videos;
    }
    void collectMetadata(File root,File current,Map<String,Map<String,String>> videos){
        File[] files=current.listFiles();if(files==null)return;
        for(File f:files){
            if(f.isDirectory()){collectMetadata(root,f,videos);continue;}
            String n=f.getName().toLowerCase(Locale.ROOT),key=null;
            if(n.equals("title.txt")||n.equals("title.md"))key="Title";
            if(n.equals("description.txt")||n.equals("description.md"))key="Description";
            if(n.equals("hashtags.txt")||n.equals("hashtags.md")||n.equals("tags.txt"))key="Hashtags";
            if(key!=null){
                try{
                    String rel=root.toURI().relativize(f.getParentFile().toURI()).getPath();
                    if(rel.length()==0)rel="Video";
                    String value=new String(java.nio.file.Files.readAllBytes(f.toPath()),"UTF-8").trim();
                    videos.computeIfAbsent(rel,k->new LinkedHashMap<>()).put(key,value);
                }catch(Exception ignored){}
            }
        }
    }
    void readZip(Uri uri){
        Map<String,Map<String,String>> videos=new LinkedHashMap<>(); long total=0;
        try(InputStream raw=getContentResolver().openInputStream(uri);ZipInputStream z=new ZipInputStream(new BufferedInputStream(raw))){
            ZipEntry e;while((e=z.getNextEntry())!=null){
                if(e.isDirectory())continue;String path=e.getName().replace('\\','/');
                String name=path.substring(path.lastIndexOf('/')+1).toLowerCase(Locale.ROOT),key=null;
                if(name.equals("title.txt")||name.equals("title.md"))key="Title";
                if(name.equals("description.txt")||name.equals("description.md"))key="Description";
                if(name.equals("hashtags.txt")||name.equals("hashtags.md")||name.equals("tags.txt"))key="Hashtags";
                if(key==null)continue;
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
                while((n=z.read(buf))>0){total+=n;if(total>20*1024*1024)throw new IOException("Metadata exceeds 20 MB");out.write(buf,0,n);}
                String folder=path.contains("/")?path.substring(0,path.lastIndexOf('/')):"Video";
                videos.computeIfAbsent(folder,k->new LinkedHashMap<>()).put(key,out.toString("UTF-8").trim());
            }
            showResults(videos);
        }catch(Exception ex){Toast.makeText(this,"ZIP error: "+ex.getMessage(),Toast.LENGTH_LONG).show();}
    }
    void showResults(Map<String,Map<String,String>> videos){
        if(videos.isEmpty()){Toast.makeText(this,"No title, description or hashtags text files found.",Toast.LENGTH_LONG).show();return;}
        page.removeAllViews();page.addView(txt("ZIP Files Reader",25,true,0xff261e35));
        Button back=new Button(this);back.setText("Back to Home");back.setOnClickListener(v->home());page.addView(back);
        page.addView(txt(videos.size()+" video folder(s) found",14,false,0xff766d82));
        for(String folder:videos.keySet()){
            page.addView(txt(folder,18,true,0xff342b43),params(-1,-2,0,dp(18),0,dp(4)));
            for(String field:new String[]{"Title","Description","Hashtags"}){
                String value=videos.get(folder).get(field);
                page.addView(txt(field,15,true,0xff342b43),params(-1,-2,0,dp(9),0,dp(3)));
                TextView body=txt(value==null?"(Not found)":value,14,false,0xff393342);
                body.setPadding(dp(10),dp(9),dp(10),dp(9));body.setBackgroundColor(Color.WHITE);page.addView(body);
                Button copy=new Button(this);copy.setText("Copy "+field);copy.setAllCaps(false);copy.setEnabled(value!=null&&!value.isEmpty());
                copy.setOnClickListener(v->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText(field,value));Toast.makeText(this,field+" copied",Toast.LENGTH_SHORT).show();});
                page.addView(copy);
            }
        }
    }
    Set<String> savedExtractions(){
        return new LinkedHashSet<>(getPreferences(MODE_PRIVATE).getStringSet("extracted_library",new HashSet<>()));
    }
    void zipManager(){
        page.removeAllViews();
        page.addView(txt("ZIP Manager",25,true,0xff261e35));
        page.addView(txt("Add ZIP extracts it into ContentPilot storage. The original ZIP is deleted only after extraction succeeds and only if Android's file provider allows deletion.",13,false,0xff766d82),params(-1,-2,0,dp(8),0,dp(12)));
        Button add=new Button(this);add.setText("＋ Add ZIP");add.setAllCaps(false);add.setOnClickListener(v->pickZipForImport());page.addView(add);
        Button back=new Button(this);back.setText("Back to Home");back.setAllCaps(false);back.setOnClickListener(v->home());page.addView(back);
        Set<String> saved=savedExtractions();
        page.addView(txt("Saved extracted folders ("+saved.size()+")",17,true,0xff342b43),params(-1,-2,0,dp(16),0,dp(8)));
        if(saved.isEmpty()){
            page.addView(txt("No extracted ZIPs yet. Tap Add ZIP to import your first Gemini ZIP.",14,false,0xff766d82));
            return;
        }
        for(String folderName:new ArrayList<>(saved)){
            File folder=new File(extractedRoot(),folderName);
            if(!folder.exists())continue;
            LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(12),dp(10),dp(12),dp(10));card.setBackgroundColor(Color.WHITE);card.setElevation(dp(1));page.addView(card,params(-1,-2,0,0,0,dp(10)));
            card.addView(txt(folderName,16,true,0xff342b43));
            Button view=new Button(this);view.setText("Open saved ZIP");view.setAllCaps(false);
            view.setOnClickListener(v->showSavedVideos(folder));card.addView(view);
            Button open=new Button(this);open.setText("Browse extracted files");open.setAllCaps(false);
            open.setOnClickListener(v->showExtractedFiles(folder));card.addView(open);
            LinearLayout actions=new LinearLayout(this);actions.setOrientation(0);card.addView(actions);
            Button share=new Button(this);share.setText("Share folder");share.setAllCaps(false);
            share.setOnClickListener(v->Toast.makeText(this,"Folder is saved inside ContentPilot app storage. Use Browse extracted files to view its contents.",Toast.LENGTH_LONG).show());
            actions.addView(share,new LinearLayout.LayoutParams(0,-2,1));
            Button remove=new Button(this);remove.setText("Delete saved folder");remove.setAllCaps(false);
            remove.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Delete extracted files?")
                .setMessage("This permanently deletes this saved extracted folder from ContentPilot.").setNegativeButton("Cancel",null)
                .setPositiveButton("Delete",(d,w)->{deleteTree(folder);Set<String> now=savedExtractions();now.remove(folderName);getPreferences(MODE_PRIVATE).edit().putStringSet("extracted_library",now).apply();zipManager();}).show());
            actions.addView(remove,new LinearLayout.LayoutParams(0,-2,1));
        }
    }

    void showSavedVideos(File archiveFolder){
        page.removeAllViews();
        page.addView(txt(archiveFolder.getName(),23,true,0xff261e35));
        page.addView(txt("Saved videos and their metadata",14,false,0xff766d82),params(-1,-2,0,dp(5),0,dp(10)));
        Button back=new Button(this);back.setText("Back to Saved ZIPs");back.setAllCaps(false);
        back.setOnClickListener(v->zipManager());page.addView(back);
        Map<String,Map<String,String>> metadata=readExtractedMetadata(archiveFolder);
        List<File> videos=new ArrayList<>();
        collectVideoFiles(archiveFolder,videos);
        if(videos.isEmpty() && metadata.isEmpty()){
            page.addView(txt("No video files or metadata were found in this saved folder.",14,false,0xff766d82));
            return;
        }
        for(File video:videos){
            String rel=archiveFolder.toURI().relativize(video.toURI()).getPath();
            String parent=archiveFolder.toURI().relativize(video.getParentFile().toURI()).getPath();
            if(parent.length()==0)parent="Video";
            Map<String,String> fields=findMetadataForVideo(metadata,parent);
            LinearLayout card=new LinearLayout(this);card.setOrientation(1);
            card.setPadding(dp(12),dp(10),dp(12),dp(10));card.setBackgroundColor(Color.WHITE);
            card.setElevation(dp(2));page.addView(card,params(-1,-2,0,0,0,dp(12)));
            card.addView(txt("🎬 "+video.getName(),17,true,0xff342b43));
            card.addView(txt(rel+" • "+android.text.format.Formatter.formatFileSize(this,video.length()),12,false,0xff766d82));
            Button download=new Button(this);download.setText("Download video");download.setAllCaps(false);
            download.setOnClickListener(v->copyFileToDownloads(video,"video/mp4"));
            card.addView(download);
            for(String field:new String[]{"Title","Description","Hashtags"}){
                String value=fields.get(field);
                LinearLayout line=new LinearLayout(this);line.setOrientation(0);
                line.setGravity(Gravity.CENTER_VERTICAL);card.addView(line);
                TextView label=txt(field,13,true,0xff342b43);
                line.addView(label,new LinearLayout.LayoutParams(0,-2,1));
                Button copy=new Button(this);copy.setText("Copy");copy.setAllCaps(false);
                copy.setEnabled(value!=null&&!value.isEmpty());
                copy.setOnClickListener(v->{
                    ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText(field,value));
                    Toast.makeText(this,field+" copied",Toast.LENGTH_SHORT).show();
                });
                line.addView(copy);
            }
        }
        if(videos.isEmpty()){
            page.addView(txt("No MP4/video files found. Metadata folders:",16,true,0xff342b43));
            for(String name:metadata.keySet()){
                Map<String,String> fields=metadata.get(name);
                LinearLayout card=new LinearLayout(this);card.setOrientation(1);
                card.setPadding(dp(12),dp(10),dp(12),dp(10));card.setBackgroundColor(Color.WHITE);
                page.addView(card,params(-1,-2,0,0,0,dp(10)));
                card.addView(txt(name,16,true,0xff342b43));
                for(String field:new String[]{"Title","Description","Hashtags"}){
                    String value=fields.get(field);
                    Button copy=new Button(this);copy.setText("Copy "+field);copy.setAllCaps(false);
                    copy.setEnabled(value!=null&&!value.isEmpty());
                    copy.setOnClickListener(v->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText(field,value));Toast.makeText(this,field+" copied",Toast.LENGTH_SHORT).show();});
                    card.addView(copy);
                }
            }
        }
    }

    Map<String,String> findMetadataForVideo(Map<String,Map<String,String>> all,String parent){
        if(all.containsKey(parent))return all.get(parent);
        for(String key:all.keySet())if(parent.endsWith(key)||key.endsWith(parent))return all.get(key);
        if(all.size()==1)return all.values().iterator().next();
        return new HashMap<>();
    }

    void collectVideoFiles(File dir,List<File> out){
        File[] children=dir.listFiles();if(children==null)return;
        Arrays.sort(children);
        for(File f:children){
            if(f.isDirectory())collectVideoFiles(f,out);
            else{
                String n=f.getName().toLowerCase(Locale.ROOT);
                if(n.endsWith(".mp4")||n.endsWith(".mov")||n.endsWith(".webm")||n.endsWith(".mkv"))out.add(f);
            }
        }
    }

    void copyFileToDownloads(File source,String mime){
        try{
            ContentValues cv=new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME,source.getName());
            cv.put(MediaStore.Downloads.MIME_TYPE,mime);
            cv.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/ContentPilot/Videos");
            Uri dest=getContentResolver().insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),cv);
            if(dest==null)throw new IOException("Could not create download file");
            try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(dest)){
                byte[] b=new byte[8192];int n;while((n=in.read(b))>0)out.write(b,0,n);
            }
            Toast.makeText(this,"Video saved to Downloads/ContentPilot/Videos",Toast.LENGTH_LONG).show();
        }catch(Exception e){Toast.makeText(this,"Video download failed: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    }

    void showExtractedFiles(File folder){
        page.removeAllViews();page.addView(txt(folder.getName(),22,true,0xff261e35));
        Button back=new Button(this);back.setText("Back to ZIP Manager");back.setOnClickListener(v->zipManager());page.addView(back);
        listFilesInto(folder,folder);
    }
    void listFilesInto(File root,File current){
        File[] children=current.listFiles();if(children==null)return;
        Arrays.sort(children);
        for(File f:children){
            String rel=root.toURI().relativize(f.toURI()).getPath();
            page.addView(txt((f.isDirectory()?"📁 ":"📄 ")+rel,14,f.isDirectory(),0xff393342),params(-1,-2,dp(8),dp(4),0,dp(4)));
            if(f.isDirectory())listFilesInto(root,f);
            else if(f.length()<2*1024*1024){
                Button open=new Button(this);open.setText("Open / Share file");open.setAllCaps(false);
                open.setOnClickListener(v->{try{
                    android.content.ContentValues cv=new android.content.ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME,f.getName());cv.put(MediaStore.Downloads.MIME_TYPE,"text/plain");
                    cv.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/ContentPilot/Extracted");
                    Uri u=getContentResolver().insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),cv);
                    if(u!=null){try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(u)){byte[] b=new byte[4096];int n;while((n=in.read(b))>0)out.write(b,0,n);}Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(u,"text/plain");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}
                }catch(Exception ex){Toast.makeText(this,"Could not open file: "+ex.getMessage(),Toast.LENGTH_LONG).show();}});
                page.addView(open);
            }
        }
    }

    void openApp(String pkg,String url){
        Intent i=getPackageManager().getLaunchIntentForPackage(pkg);
        if(i!=null)startActivity(i);else startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
    }
    void downloadSkill(){
        try(InputStream in=getAssets().open(SKILL)){
            ContentValues cv=new ContentValues();cv.put(MediaStore.Downloads.DISPLAY_NAME,SKILL);
            cv.put(MediaStore.Downloads.MIME_TYPE,"application/zip");
            cv.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/ContentPilot");
            Uri u=getContentResolver().insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),cv);
            if(u==null)throw new IOException("Could not create download");
            try(OutputStream out=getContentResolver().openOutputStream(u)){byte[] b=new byte[8192];int n;while((n=in.read(b))>0)out.write(b,0,n);}
            Toast.makeText(this,"Saved to Downloads/ContentPilot",Toast.LENGTH_LONG).show();refreshStatus();
        }catch(Exception e){Toast.makeText(this,"Download failed: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    boolean hasSkill(){
        String[] proj={MediaStore.Downloads._ID};
        String sel=MediaStore.Downloads.DISPLAY_NAME+"=? AND "+MediaStore.Downloads.RELATIVE_PATH+"=?";
        try(Cursor c=getContentResolver().query(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL),proj,sel,
            new String[]{SKILL,Environment.DIRECTORY_DOWNLOADS+"/ContentPilot/"},null)){return c!=null&&c.moveToFirst();}
        catch(Exception e){return false;}
    }
    void refreshStatus(){if(status!=null){boolean ok=hasSkill();status.setText(ok?"Status: Downloaded on this device ✓":"Status: Not downloaded on this device");status.setTextColor(ok?0xff237d4b:0xffa05b28);}}
}
