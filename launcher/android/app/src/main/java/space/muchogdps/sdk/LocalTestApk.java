package space.muchogdps.sdk;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.*;

final class LocalTestApk {
    static final String KEY="muchosdk-local-test-v1";
    static final long LIMIT=512L*1024*1024;
    static void transfer(InputStream in,OutputStream out,long limit)throws IOException{
        if(in==null||out==null)throw new IOException("Cannot open document");
        byte[] buf=new byte[65536];long total=0;int n;
        while((n=in.read(buf))!=-1){total+=n;if(total>limit)throw new IOException("Size limit exceeded");out.write(buf,0,n);}
    }
    static String prepare(Context c,Uri input,Uri output)throws Exception{
        File src=File.createTempFile("mucho-input-",".apk",c.getCacheDir());
        File unsigned=null,signed=null;
        try{
            unsigned=File.createTempFile("mucho-unsigned-",".apk",c.getCacheDir());
            signed=File.createTempFile("mucho-signed-",".apk",c.getCacheDir());
            try(InputStream in=c.getContentResolver().openInputStream(input);OutputStream out=new FileOutputStream(src)){transfer(in,out,LIMIT);}
            PackageInfo pkg=c.getPackageManager().getPackageArchiveInfo(src.getPath(),0);
            if(pkg==null||!"1.81".equals(pkg.versionName)||pkg.versionCode!=20)throw new IOException("Only legacy GD 1.81 / versionCode 20 is supported in this test");
            if(pkg.applicationInfo==null||(pkg.applicationInfo.flags&ApplicationInfo.FLAG_EXTRACT_NATIVE_LIBS)==0)throw new IOException("APK must support extracted native libraries");
            Set<String> abis=new TreeSet<>();
            try(ZipFile zip=new ZipFile(src);ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(unsigned)))){
                if(zip.getEntry("classes.dex")==null||zip.getEntry("classes2.dex")!=null)throw new IOException("Expected single-dex legacy APK");
                byte[] dex;
                try(InputStream in=zip.getInputStream(zip.getEntry("classes.dex"));InputStream helper=c.getAssets().open("frame-probe.dex")){dex=DexPatch.patch(in,helper);}
                Enumeration<? extends ZipEntry> entries=zip.entries();
                Set<String> seen=new HashSet<>();long total=0;
                while(entries.hasMoreElements()){
                    ZipEntry e=entries.nextElement();String name=e.getName();
                    if(!seen.add(name))throw new IOException("Duplicate ZIP entry");
                    if(name.startsWith("/")||name.contains("../")||name.contains("\\"))throw new IOException("Invalid ZIP entry");
                    if(name.startsWith("META-INF/"))continue; // replaced with our own test signature
                    if(name.endsWith("/libmucho_cocos.so"))throw new IOException("SDK already present");
                    String[] parts=name.split("/");
                    if(parts.length==3&&parts[0].equals("lib")&&(parts[2].equals("libcocos2dcpp.so")||parts[2].equals("libcocos2d.so")))abis.add(parts[1]);
                    if(e.isDirectory())continue;
                    if(e.getSize()<0||e.getSize()>LIMIT||total>LIMIT-e.getSize())throw new IOException("Expanded APK exceeds limit");
                    total+=e.getSize();
                    out.putNextEntry(new ZipEntry(name));
                    if(name.equals("classes.dex"))out.write(dex);
                    else try(InputStream in=zip.getInputStream(e)){transfer(in,out,LIMIT);}
                    out.closeEntry();
                }
                if(abis.isEmpty())throw new IOException("No legacy Cocos2d library found");
                for(String abi:abis){
                    if(!Arrays.asList("x86","x86_64","armeabi-v7a","arm64-v8a").contains(abi))throw new IOException("Unsupported ABI "+abi);
                    out.putNextEntry(new ZipEntry("lib/"+abi+"/libmucho_cocos.so"));
                    try(InputStream in=c.getAssets().open("probe-libs/"+abi+"/libmucho_cocos.so")){transfer(in,out,10*1024*1024);}
                    out.closeEntry();
                }
            }
            KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
            if(!ks.containsAlias(KEY)){
                KeyPairGenerator gen=KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA,"AndroidKeyStore");
                gen.initialize(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY)
                    .setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA1)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1).build());
                gen.generateKeyPair();
            }
            PrivateKey key=(PrivateKey)ks.getKey(KEY,null);
            X509Certificate cert=(X509Certificate)ks.getCertificate(KEY);
            ApkSigner.SignerConfig signer=new ApkSigner.SignerConfig.Builder("MUCHOTEST",key,Collections.singletonList(cert)).build();
            new ApkSigner.Builder(Collections.singletonList(signer)).setInputApk(unsigned).setOutputApk(signed)
                .setMinSdkVersion(23).setV1SigningEnabled(true).setV2SigningEnabled(true).build().sign();
            if(!new ApkVerifier.Builder(signed).setMinCheckedPlatformVersion(23).build().verify().isVerified())
                throw new IOException("Output signature verification failed");
            try(InputStream in=new FileInputStream(signed);OutputStream out=c.getContentResolver().openOutputStream(output,"wt")){transfer(in,out,LIMIT);}
            return "Test APK written and signature verified for Android 6+. ABIs: "+abis+
                "\nUse a separate emulator/test installation. This is a frame probe, not a menu hook. Logcat tag: MuchoSDK.Game";
        }finally{src.delete();if(unsigned!=null)unsigned.delete();if(signed!=null)signed.delete();}
    }
}
