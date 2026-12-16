package home.xiaodeng;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.*;
import java.nio.charset.StandardCharsets;
import javax.crypto.Cipher;

public final class Pair extends BroadcastReceiver {
    static final String ALIAS="xd.usb.1";
    static synchronized KeyStore store() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if(!ks.containsAlias(ALIAS)){
            KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
            gen.initialize(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA1,KeyProperties.DIGEST_SHA256)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP).build());
            gen.generateKeyPair();
        }
        return ks;
    }
    static String decode(String sealed) throws Exception {
        Cipher cipher=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        cipher.init(Cipher.DECRYPT_MODE,store().getKey(ALIAS,null),new javax.crypto.spec.OAEPParameterSpec("SHA-256","MGF1",java.security.spec.MGF1ParameterSpec.SHA1,javax.crypto.spec.PSource.PSpecified.DEFAULT));
        return new String(cipher.doFinal(Base64.decode(sealed,Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    static String read(Context c,String name) throws Exception {
        return decode(c.getSharedPreferences("vault",0).getString(name,""));
    }
    public void onReceive(Context c,Intent i){
        try {
            String which=i.getStringExtra("slot");
            if("status".equals(which)){
                setResultData("speech="+Ear.ready+" ai="+c.getSharedPreferences("vault",0).contains("ai")+" pc="+c.getSharedPreferences("vault",0).contains("pc"));
                return;
            }
            if("public".equals(which)){
                setResultData(Base64.encodeToString(store().getCertificate(ALIAS).getPublicKey().getEncoded(),Base64.NO_WRAP));return;
            }
            if(!"pc".equals(which)&&!"ai".equals(which))return;
            String blob=i.getStringExtra("blob");
            String clear=decode(blob);
            if(clear.length()<16 || clear.contains("\n"))throw new Exception();
            if(!c.getSharedPreferences("vault",0).edit().putString(which,blob).commit())throw new Exception();
            setResultData("paired");
        }catch(Exception e){setResultData("failed");}
    }
}
