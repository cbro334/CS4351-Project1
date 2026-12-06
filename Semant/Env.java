package Semant;
import Symbol.Symbol;
import Symbol.Table;
import Temp.Label;
import Types.NAME;
import Types.RECORD;
import Types.Type;

 class Env {
  Table venv;
  Table tenv;
  ErrorMsg.ErrorMsg errorMsg;

 private static Symbol sym(String s) {
    return Symbol.symbol(s);
  }

  private static RECORD RECORD(Symbol n, Type t, RECORD x) {
    return new RECORD(n, t, x);
  }
  private static RECORD RECORD(Symbol n, Type t) {
    return new RECORD(n, t, null);
  }

  Env(ErrorMsg.ErrorMsg err) {
    errorMsg = err;
    venv = new Table();
    tenv = new Table();

    NAME INT = new NAME(sym("int"));
    INT.bind(Semant.INT);
    tenv.put(sym("int"), INT);

    NAME CHAR = new NAME(sym("char"));
    CHAR.bind(Semant.CHAR);
    tenv.put(sym("char"), CHAR);

    NAME VOID = new NAME(sym("void"));
    VOID.bind(Semant.VOID);
    tenv.put(sym("void"), VOID);

    NAME STRING = new NAME(sym("string"));
    STRING.bind(Semant.STRING);
    tenv.put(sym("string"), STRING);
  
     venv.put(sym("printf"), new FunEntry(new Label("printf"), RECORD(sym("fmt"),
         new Types.POINTER(Semant.CHAR)), Semant.INT));
     venv.put(sym("malloc"), new FunEntry(new Label("malloc"), RECORD(sym("size"),
         Semant.INT), new Types.POINTER(Semant.VOID)));
     venv.put(sym("free"),   new FunEntry(new Label("free"),   RECORD(sym("ptr"),
         new Types.POINTER(Semant.VOID)), Semant.VOID));
  }
}

