package net.kdt.pojavlaunch.value;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.kdt.pojavlaunch.Tools;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypts sensitive fields of newly saved accounts using a device-bound Android Keystore key.
 * Legacy plaintext account files remain readable, and are encrypted on their next successful save.
 * Restoring encrypted files after removing the application may require signing in again.
 */
final class AccountSecretStore {
    private static final String ALIAS = "z3_account_fields_v1";
    private static final String[] FIELDS = {"accessToken", "clientToken", "msaRefreshToken", "otherPassword", "otherAccount"};
    private static synchronized SecretKey key(boolean create) throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.Key existing = store.getKey(ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        if (!create) throw new IOException("Account encryption key unavailable");
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build());
        return generator.generateKey();
    }
    static String encode(MinecraftAccount account) throws IOException {
        try {
            JsonObject publicData = Tools.GLOBAL_GSON.toJsonTree(account).getAsJsonObject();
            JsonObject secrets = new JsonObject();
            for (String field : FIELDS) {
                JsonElement value = publicData.remove(field);
                if (value != null) secrets.add(field, value);
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(true));
            cipher.updateAAD(account.getUniqueUUID().getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(secrets.toString().getBytes(StandardCharsets.UTF_8));
            publicData.addProperty("_z3_iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP));
            publicData.addProperty("_z3_secret_v1", Base64.encodeToString(encrypted, Base64.NO_WRAP));
            return Tools.GLOBAL_GSON.toJson(publicData);
        } catch (Exception e) {
            throw new IOException("Cannot securely save account", e);
        }
    }
    static MinecraftAccount decode(String content) throws JsonSyntaxException {
        JsonObject publicData = new JsonParser().parse(content).getAsJsonObject();
        if (!publicData.has("_z3_secret_v1")) return Tools.GLOBAL_GSON.fromJson(publicData, MinecraftAccount.class);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            byte[] iv = Base64.decode(publicData.get("_z3_iv").getAsString(), Base64.NO_WRAP);
            cipher.init(Cipher.DECRYPT_MODE, key(false), new GCMParameterSpec(128, iv));
            cipher.updateAAD(publicData.get("uniqueUUID").getAsString().getBytes(StandardCharsets.UTF_8));
            byte[] plain = cipher.doFinal(Base64.decode(publicData.get("_z3_secret_v1").getAsString(), Base64.NO_WRAP));
            JsonObject secrets = new JsonParser().parse(new String(plain, StandardCharsets.UTF_8)).getAsJsonObject();
            for (String field : FIELDS) {
                publicData.remove(field);
                if (secrets.has(field)) publicData.add(field, secrets.get(field));
            }
            publicData.remove("_z3_iv");
            publicData.remove("_z3_secret_v1");
            return Tools.GLOBAL_GSON.fromJson(publicData, MinecraftAccount.class);
        } catch (Exception e) {
            throw new JsonSyntaxException("Cannot decrypt account; sign in again if the app was reinstalled", e);
        }
    }
}
