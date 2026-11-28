package org.thoughtcrime.securesms.deltax;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.util.Locale;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.TwoArgFunction;
import org.luaj.vm2.lib.jse.JsePlatform;
import org.thoughtcrime.securesms.deltax.bridge.CoreRpcBridge;

/**
 * Core of the DeltaX plugin engine. Sets up a fresh Lua environment for each plugin and registers
 * only the engine's own helpers.
 *
 * <p>Plugins no longer receive Java objects ( {@code context}, {@code deltax} ), class loading
 * ({@code luajava.bindClass}) or any reflection bridge. Their single way to interact with the app
 * and the DeltaChat core is {@code rpc(method[, params])}, which issues a JSON-RPC request using the
 * same client as the app and blocks until the response arrives.
 */
public class LuaEngine {

  private static final String TAG = "DeltaX";
  private final Context context;

  public LuaEngine(Context context, DeltaX deltaX) {
    this.context = context.getApplicationContext();
  }

  public Globals createGlobals() {
    Globals globals = JsePlatform.standardGlobals();
    // Do not hand arbitrary Java classes/objects to plugin scripts.
    globals.set("luajava", LuaValue.NIL);
    registerLogHelper(globals);
    new CoreRpcBridge(context).register(globals);
    return globals;
  }

  public Object runScript(File file, Globals globals) {
    String name = file.getName();
    int dot = name.lastIndexOf('.');
    String scriptName = dot > 0 ? name.substring(0, dot) : name;
    globals.set("SCRIPT_NAME", LuaValue.valueOf(scriptName));
    LuaValue chunk = globals.loadfile(file.getAbsolutePath());
    return chunk.call();
  }

  private void registerLogHelper(Globals globals) {
    globals.set(
        "log",
        new TwoArgFunction() {
          @Override
          public LuaValue call(LuaValue level, LuaValue message) {
            String lvl = level.tojstring().toUpperCase(Locale.ROOT);
            String msg = message.tojstring();
            switch (lvl) {
              case "ERROR":
              case "SEVERE":
                Log.e(TAG, msg);
                break;
              case "WARN":
              case "WARNING":
                Log.w(TAG, msg);
                break;
              case "DEBUG":
                Log.d(TAG, msg);
                break;
              case "VERBOSE":
                Log.v(TAG, msg);
                break;
              default:
                Log.i(TAG, msg);
            }
            return LuaValue.NIL;
          }
        });
  }
}
