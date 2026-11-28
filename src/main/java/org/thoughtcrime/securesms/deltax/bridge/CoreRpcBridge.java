package org.thoughtcrime.securesms.deltax.bridge;

import android.content.Context;
import chat.delta.rpc.Rpc;
import chat.delta.rpc.RpcException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.VarArgFunction;
import org.thoughtcrime.securesms.connect.DcHelper;
import org.thoughtcrime.securesms.deltax.LuaTableUtil;

/**
 * The only supported way for a DeltaX plugin to interact with the application and the DeltaChat
 * core: send a JSON-RPC request through the very same client the app uses, then block until the
 * matching response arrives.
 *
 * <p>No Java objects, classes or reflection helpers are exposed to Lua anymore. Everything that
 * used to be done by poking at app internals must now be expressed as a core RPC call.
 *
 * <p>Lua API: {@code rpc(method[, params])}, where {@code params} is an array-like Lua table:
 * {@code rpc("method", {p1, p2})} sends {@code "params": [p1, p2]}. With no params, an empty
 * positional parameter list is sent.
 *
 * <p>The JSON result is converted back into a Lua value by {@link LuaTableUtil}; RPC errors are
 * raised as {@link LuaError} so plugin code can handle them with {@code pcall}.
 */
public class CoreRpcBridge {

  /**
   * A named (rather than anonymous) TypeReference is required here: R8 strips the generic signature
   * of anonymous classes that are not explicitly kept, and Jackson then throws "TypeReference
   * constructed without actual type information". See proguard-rules.pro.
   */
  private static final class JsonNodeResultType extends TypeReference<JsonNode> {}

  private static final TypeReference<JsonNode> JSON_NODE_TYPE = new JsonNodeResultType();

  private final Context context;

  public CoreRpcBridge(Context context) {
    this.context = context;
  }

  public void register(Globals globals) {
    globals.set(
        "rpc",
        new VarArgFunction() {
          @Override
          public LuaValue invoke(Varargs args) {
            if (args.narg() < 1 || args.narg() > 2) {
              throw new LuaError("rpc(method[, params]) expects 1 or 2 arguments");
            }
            String method = args.arg1().checkjstring();
            return callCore(method, parseParams(args));
          }
        });
  }

  private JsonNode[] parseParams(Varargs args) {
    if (args.narg() == 1) {
      return new JsonNode[0];
    }
    LuaValue value = args.arg(2);
    if (!value.istable()) {
      throw new LuaError("rpc params must be an array-like table");
    }
    JsonNode json = LuaTableUtil.luaToJson(value);
    if (json.isObject() && json.size() == 0) {
      // An empty Lua table has no keys; treat it like no parameters.
      return new JsonNode[0];
    }
    if (!json.isArray()) {
      throw new LuaError("rpc params must be an array-like table");
    }
    JsonNode[] params = new JsonNode[json.size()];
    for (int i = 0; i < params.length; i++) {
      params[i] = json.get(i);
    }
    return params;
  }

  private LuaValue callCore(String method, JsonNode[] params) {
    Rpc rpc;
    try {
      rpc = DcHelper.getRpc(context);
    } catch (RuntimeException e) {
      throw new LuaError("RPC " + method + " is unavailable: " + e.getMessage());
    }
    JsonNode result;
    try {
      result = rpc.transport.callForResult(JSON_NODE_TYPE, method, params);
    } catch (RpcException e) {
      throw new LuaError("RPC " + method + " failed: " + e.getMessage());
    } catch (RuntimeException e) {
      // Nothing from the bridge may escape as a raw Java exception: a Lua pcall must be able to
      // catch every RPC failure, including Jackson/R8 type-resolution problems.
      throw new LuaError("RPC " + method + " internal error: " + e.getMessage());
    }
    return LuaTableUtil.jsonToLua(result);
  }
}
