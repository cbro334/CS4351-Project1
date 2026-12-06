package Semant;

import Symbol.Symbol;
import Temp.Label;
import Translate.Access;
import Translate.AccessList;
import Translate.Exp;
import Translate.ExpList;
import Translate.Frag;
import Translate.Level;
import Translate.Translate;
import Types.Type;

public class Semant {
  Env env;
  Translate translate;
  Level level;
  Label breakLabel = null;
  Label continueLabel = null;
  Type currentReturnType = VOID;

  public Semant(Translate translate, ErrorMsg.ErrorMsg err) {
    this(new Env(err), translate, new Level(translate.frame));
  }

  Semant(Env e, Translate t, Level l) {
    env = e;
    translate = t;
    level = l;
  }

  static final Types.VOID   VOID   = new Types.VOID();
  static final Types.INT    INT    = new Types.INT();
  static final Types.CHAR   CHAR   = new Types.CHAR();
  static final Types.STRING STRING = new Types.STRING();
  static final Types.NIL    NIL    = new Types.NIL();

  private void error(int pos, String msg) {
    env.errorMsg.error(pos, msg);
  }

  public Frag transProg(Absyn.ProgramNode prog) {
    if (prog == null) return translate.getResult();
    new FindEscape.FindEscape(prog);
    for (Absyn.DecList d = prog.declarations; d != null; d = d.tail) {
      transTopDec(d.head);
    }
    return translate.getResult();
  }

  private int sizeOf(Type t) {
    if (t == null) return 4;
    Type a = t.actual();
    if (a instanceof Types.CHAR) return 1;
    if (a instanceof Types.INT) return 4;
    if (a instanceof Types.POINTER || a instanceof Types.STRING || a instanceof Types.FUNCTION) return 4;
    if (a instanceof Types.VOID) return 0;
    if (a instanceof Types.ARRAY) return sizeOf(((Types.ARRAY) a).element);
    if (a instanceof Types.RECORD) {
      int total = 0;
      for (Types.RECORD f = (Types.RECORD) a; f != null; f = f.tail) {
        int fSize = sizeOf(f.fieldType);
        int align = Math.min(4, Math.max(1, fSize));
        total = (total + align - 1) & ~(align - 1);
        total += fSize;
      }
      return Math.max(1, (total + 3) & ~3);
    }
    return 4;
  }

  private Type resolveTypeString(String raw, int pos) {
  if (raw == null) return INT;
  String s = raw.trim();
  int arrayDepth = 0;
  while (s.endsWith("]")) {
    int open = s.lastIndexOf('[');
    if (open < 0) break;
    arrayDepth++;
    s = s.substring(0, open).trim();
  }
  int ptrDepth = 0;
  while (s.endsWith("*")) {
    ptrDepth++;
    s = s.substring(0, s.length() - 1).trim();
  }
  String[] tokens = s.split("\\s+");
  String baseName = tokens[tokens.length - 1];
  Type base;
  if (baseName.equals("int") || baseName.equals("long") || baseName.equals("short") || baseName.equals("unsigned") || baseName.equals("signed")) {
    base = INT;
  } else if (baseName.equals("char")) {
    base = CHAR;
  } else if (baseName.equals("void")) {
    base = VOID;
  } else if (baseName.equals("string")) {
    base = STRING;
  } else {
    Type found = (Type) env.tenv.get(Symbol.symbol(baseName));
    if (found != null) base = found;
    else {
      error(pos, "unknown type: " + baseName);
      base = INT;
    }
  }
  for (int i = 0; i < ptrDepth; i++) base = new Types.POINTER(base);
  for (int i = 0; i < arrayDepth; i++) base = new Types.ARRAY(base);
  return base;
}
  private boolean isNumeric(Type t) {
    Type a = t.actual();
    return (a instanceof Types.INT) || (a instanceof Types.CHAR);
  }

  private boolean isPointer(Type t) {
    Type a = t.actual();
    return (a instanceof Types.POINTER) || (a instanceof Types.ARRAY) || (a instanceof Types.STRING);
  }

  private Type elementType(Type t) {
    Type a = t.actual();
    if (a instanceof Types.POINTER) return ((Types.POINTER) a).element;
    if (a instanceof Types.ARRAY) return ((Types.ARRAY) a).element;
    if (a instanceof Types.STRING) return CHAR;
    return INT;
  }

  private boolean compatible(Type target, Type source) {
    Type a = target.actual();
    Type b = source.actual();
    if (a == b) return true;
    if (isNumeric(a) && isNumeric(b)) return true;
    if (a instanceof Types.POINTER && b instanceof Types.NIL) return true;
    if (a instanceof Types.POINTER && b instanceof Types.POINTER) {
      Type ea = ((Types.POINTER) a).element.actual();
      Type eb = ((Types.POINTER) b).element.actual();
      if (ea instanceof Types.VOID || eb instanceof Types.VOID) return true;
      return compatible(ea, eb);
    }
    if (a instanceof Types.POINTER && (b instanceof Types.ARRAY || b instanceof Types.STRING)) return true;
    if (a instanceof Types.STRING && (b instanceof Types.POINTER || b instanceof Types.STRING)) return true;
    return a.coerceTo(b);
  }

  private void transTopDec(Absyn.Dec d) {
    if (d == null) return;
    if (d instanceof Absyn.TypedefDecl) {
      Absyn.TypedefDecl td = (Absyn.TypedefDecl) d;
      Type t = resolveTypeString(td.type, td.pos);
      Types.NAME name = new Types.NAME(td.alias);
      name.bind(t);
      env.tenv.put(td.alias, name);
    } else if (d instanceof Absyn.StructUnionDecl) {
      transStructUnion((Absyn.StructUnionDecl) d);
    } else if (d instanceof Absyn.EnumDecl) {
      Absyn.EnumDecl ed = (Absyn.EnumDecl) d;
      if (ed.name != null) {
        Types.NAME name = new Types.NAME(ed.name);
        name.bind(INT);
        env.tenv.put(ed.name, name);
      }
      for (Absyn.ExpList m = ed.members; m != null; m = m.tail) {
        if (m.head instanceof Absyn.EnumMemberExp) {
          env.venv.put(((Absyn.EnumMemberExp) m.head).name, new VarEntry(INT, null));
        }
      }
    } else if (d instanceof Absyn.VarDecl) {
      transGlobalVar((Absyn.VarDecl) d);
    } else if (d instanceof Absyn.FunPrototypeDecl) {
      Absyn.FunPrototypeDecl fp = (Absyn.FunPrototypeDecl) d;
      Type ret = resolveTypeString(fp.type, fp.pos);
      Types.RECORD formals = buildParamRecord(fp.parameters, fp.pos);
      if (env.venv.get(fp.name) == null) {
        env.venv.put(fp.name, new FunEntry(new Label(fp.name.toString()), formals, ret, false));
      }
    } else if (d instanceof Absyn.FunDecl) {
      transFunDecl((Absyn.FunDecl) d);
    }
  }

  private void transStructUnion(Absyn.StructUnionDecl sd) {
    Types.NAME structName = null;
    if (sd.name != null) {
      structName = new Types.NAME(sd.name);
      env.tenv.put(sd.name, structName);
    }
    Types.RECORD head = null, tail = null;
    for (Absyn.DecList fl = sd.fields; fl != null; fl = fl.tail) {
      if (fl.head instanceof Absyn.VarDecl) {
        Absyn.VarDecl f = (Absyn.VarDecl) fl.head;
        Type ft = resolveTypeString(f.type, f.pos);
        Types.RECORD node = new Types.RECORD(f.name, ft, null);
        if (head == null) head = tail = node;
        else tail = tail.tail = node;
      }
    }
    if (structName != null) structName.bind(head);
  }

private void transGlobalVar(Absyn.VarDecl vd) {
    Type ty = resolveTypeString(vd.type, vd.pos);
    Label lab = new Label(vd.name.toString());

    int bytes = sizeOf(ty);

    // Calculate the complete storage size for arrays.
    if (ty.actual() instanceof Types.ARRAY) {
      Type base = ty.actual();

      while (base.actual() instanceof Types.ARRAY) {
        base = ((Types.ARRAY) base.actual()).element;
      }

      int elementSize = sizeOf(base);
      int count = 1;

      for (int i = 0; i < vd.type.length(); i++) {
        if (vd.type.charAt(i) == '[') {
          int end = vd.type.indexOf(']', i);

          if (end > i + 1) {
            count *= Integer.parseInt(
                vd.type.substring(i + 1, end)
            );
          }
        }
      }

      bytes = elementSize * count;
    }

    Access acc = new Access(
        lab,
        ty.actual() instanceof Types.ARRAY
    );

    translate.globalVar(lab, bytes);
    env.venv.put(vd.name, new VarEntry(ty, acc));

    if (vd.initializer != null) {
      ExpTy init = transExp(vd.initializer);

      if (!compatible(ty, init.ty)) {
        error(vd.pos, "incompatible initializer type for " + vd.name);
      }
    }
}


  private Types.RECORD buildParamRecord(Absyn.ExpList params, int pos) {
    Types.RECORD head = null, tail = null;
    int idx = 0;
    for (Absyn.ExpList p = params; p != null; p = p.tail) {
      if (p.head instanceof Absyn.ParamExp) {
        Absyn.ParamExp pe = (Absyn.ParamExp) p.head;
        Type pt = resolveTypeString(pe.type, pe.pos);
        if (pt.actual() instanceof Types.VOID && params.tail == null && pe.name == null) return null;
        Symbol sym = (pe.name != null) ? Symbol.symbol(pe.name) : Symbol.symbol("arg" + idx++);
        Types.RECORD node = new Types.RECORD(sym, pt, null);
        if (head == null) head = tail = node;
        else tail = tail.tail = node;
      }
    }
    return head;
  }

  private void transFunDecl(Absyn.FunDecl fd) {
    Type ret = resolveTypeString(fd.type, fd.pos);
    Types.RECORD formals = buildParamRecord(fd.parameters, fd.pos);
    Label fnLabel = new Label(fd.name.toString());

    Entry existing = (Entry) env.venv.get(fd.name);
    if (existing instanceof FunEntry && ((FunEntry) existing).isDefined) {
      error(fd.pos, "redefinition of function " + fd.name);
    }
    env.venv.put(fd.name, new FunEntry(fnLabel, formals, ret, true));

    Util.BoolList esc = null, escTail = null;
    for (Absyn.ExpList p = fd.parameters; p != null; p = p.tail) {
      if (p.head instanceof Absyn.ParamExp) {
        Absyn.ParamExp pe = (Absyn.ParamExp) p.head;
        if (resolveTypeString(pe.type, pe.pos).actual() instanceof Types.VOID && fd.parameters.tail == null && pe.name == null) break;
        Util.BoolList node = new Util.BoolList(pe.escape, null);
        if (esc == null) esc = escTail = node;
        else escTail = escTail.tail = node;
      }
    }

    Level fnLevel = new Level(level, fd.name, esc);
    env.venv.beginScope();
    env.tenv.beginScope();

    AccessList accList = fnLevel.formals;
    Types.RECORD rec = formals;
    while (rec != null && accList != null) {
      env.venv.put(rec.fieldName, new VarEntry(rec.fieldType, accList.head));
      rec = rec.tail;
      accList = accList.tail;
    }

    Semant bodySemant = new Semant(env, translate, fnLevel);
    bodySemant.currentReturnType = ret;
    Exp bodyExp = bodySemant.transStm(fd.body);
    translate.procEntryExit(fnLevel, bodyExp);

    env.tenv.endScope();
    env.venv.endScope();
  }

  private Exp transStm(Absyn.Stm s) {
    if (s == null) return translate.NilExp();
    if (s instanceof Absyn.CompoundStm) {
      Absyn.CompoundStm cs = (Absyn.CompoundStm) s;
      env.venv.beginScope();
      env.tenv.beginScope();
      ExpList listHead = new ExpList(null, null), tail = listHead;
      for (Absyn.DecList d = cs.declarations; d != null; d = d.tail) {
        Exp decExp = transLocalDec(d.head);
        if (decExp != null) tail = tail.tail = new ExpList(decExp, null);
      }
      for (Absyn.StmList st = cs.statements; st != null; st = st.tail) {
        Exp stmExp = transStm(st.head);
        if (stmExp != null) tail = tail.tail = new ExpList(stmExp, null);
      }
      env.tenv.endScope();
      env.venv.endScope();
     return translate.SeqExp(listHead.tail);
    }
    if (s instanceof Absyn.ExpStm) {
      Absyn.ExpStm es = (Absyn.ExpStm) s;
      return (es.exp == null) ? translate.NilExp() : transExp(es.exp).exp;
    }
    if (s instanceof Absyn.IfStm) {
      Absyn.IfStm is = (Absyn.IfStm) s;
      ExpTy cond = transExp(is.condition);
      Exp thenExp = transStm(is.thenStm);
      Exp elseExp = (is.elseStm != null) ? transStm(is.elseStm) : null;
      return translate.IfExp(cond.exp, thenExp, elseExp);
    }
    if (s instanceof Absyn.WhileStm) {
      Absyn.WhileStm ws = (Absyn.WhileStm) s;
      Label done = new Label();
      Label oldBreak = breakLabel, oldCont = continueLabel;
      breakLabel = done;
      continueLabel = new Label();
      ExpTy cond = transExp(ws.condition);
      Exp body = transStm(ws.body);
      breakLabel = oldBreak;
      continueLabel = oldCont;
      return translate.WhileExp(cond.exp, body, done);
    }
    if (s instanceof Absyn.DoWhileStm) {
      Absyn.DoWhileStm ds = (Absyn.DoWhileStm) s;
      Label done = new Label();
      Label oldBreak = breakLabel, oldCont = continueLabel;
      breakLabel = done;
      continueLabel = new Label();
      Exp body = transStm(ds.body);
      ExpTy cond = transExp(ds.condition);
      breakLabel = oldBreak;
      continueLabel = oldCont;
      return translate.DoWhileExp(body, cond.exp, done);
    }
    if (s instanceof Absyn.ForLoop) {
      Absyn.ForLoop fl = (Absyn.ForLoop) s;
      Label stepLab = new Label(), doneLab = new Label();
      Label oldBreak = breakLabel, oldCont = continueLabel;
      breakLabel = doneLab;
      continueLabel = stepLab;
      Exp initExp = transStm(fl.initialization);
      Exp condExp = (fl.condition != null) ? transStm(fl.condition) : translate.IntExp(1);
      Exp incExp = (fl.increment != null) ? transExp(fl.increment).exp : translate.NilExp();
      Exp bodyExp = transStm(fl.body);
      breakLabel = oldBreak;
      continueLabel = oldCont;
      return translate.ForExp(initExp, condExp, incExp, bodyExp, stepLab, doneLab);
    }
    if (s instanceof Absyn.ReturnStm) {
      Absyn.ReturnStm rs = (Absyn.ReturnStm) s;
      if (rs.value == null) {
        if (!(currentReturnType.actual() instanceof Types.VOID)) error(rs.pos, "non-void function must return a value");
        return translate.NilExp();
      }
      ExpTy retVal = transExp(rs.value);
      if (!compatible(currentReturnType, retVal.ty)) error(rs.pos, "incompatible return type");
      return retVal.exp;
    }
    if (s instanceof Absyn.BreakStm) {
      if (breakLabel == null) error(s.pos, "break statement not within loop");
      return translate.NilExp();
    }
    if (s instanceof Absyn.ContinueStm) {
      if (continueLabel == null) error(s.pos, "continue statement not within loop");
      return translate.NilExp();
    }
    return translate.Error();
  }

  private Exp transLocalDec(Absyn.Dec d) {
    if (d instanceof Absyn.VarDecl) {
      Absyn.VarDecl vd = (Absyn.VarDecl) d;
      Type ty = resolveTypeString(vd.type, vd.pos);
      int bytes = sizeOf(ty);
      Access acc = level.allocLocal(vd.escape);
      env.venv.put(vd.name, new VarEntry(ty, acc));
      if (vd.initializer != null) {
        ExpTy init = transExp(vd.initializer);
        if (!compatible(ty, init.ty)) error(vd.pos, "incompatible initializer for " + vd.name);
        Exp lhs = translate.SimpleVar(acc, level, bytes);
        if (ty.actual() instanceof Types.RECORD) return translate.StructAssignExp(lhs, init.exp, bytes);
        return translate.AssignExp(lhs, init.exp);
      }
      return null;
    }
    transTopDec(d);
    return null;
  }

  ExpTy transExp(Absyn.Exp e) {
    if (e == null) return new ExpTy(translate.NilExp(), VOID);
    ExpTy res;
    if (e instanceof Absyn.IntExp) {
  Absyn.IntExp ie = (Absyn.IntExp) e;
  int value = (ie.lexeme != null)
      ? Integer.parseInt(ie.lexeme)
      : ie.value;

  res = new ExpTy(translate.IntExp(value), INT);
}
    else if (e instanceof Absyn.CharExp) {
      String v = ((Absyn.CharExp) e).value;
      res = new ExpTy(translate.IntExp((v != null && v.length() > 0) ? v.charAt(0) : 0), CHAR);
    } else if (e instanceof Absyn.StringExp) res = new ExpTy(translate.StringExp(((Absyn.StringExp) e).value), new Types.POINTER(CHAR));
    else if (e instanceof Absyn.NilExp) res = new ExpTy(translate.NilExp(), NIL);
    else if (e instanceof Absyn.ParenExp) res = transExp(((Absyn.ParenExp) e).inner);
    else if (e instanceof Absyn.VarExp) res = transVar(((Absyn.VarExp) e).var);
    else if (e instanceof Absyn.MemberExp) res = transMember((Absyn.MemberExp) e);
    else if (e instanceof Absyn.ArrayRefExp) {
      Absyn.ArrayRefExp ar = (Absyn.ArrayRefExp) e;
      ExpTy arr = transExp(ar.array), idx = transExp(ar.index);
      Type elemTy = elementType(arr.ty);
      res = new ExpTy(translate.SubscriptVar(arr.exp, idx.exp, sizeOf(elemTy)), elemTy);
    } else if (e instanceof Absyn.UnaryOpExp) res = transUnary((Absyn.UnaryOpExp) e);
    else if (e instanceof Absyn.AssignExp) res = transAssign((Absyn.AssignExp) e);
    else if (e instanceof Absyn.OpExp) res = transOp((Absyn.OpExp) e);
    else if (e instanceof Absyn.CallExp) res = transCall((Absyn.CallExp) e);
    else if (e instanceof Absyn.CastExp) {
      Absyn.CastExp ce = (Absyn.CastExp) e;
      res = new ExpTy(transExp(ce.expression).exp, resolveTypeString(ce.targetType, ce.pos));
    } else if (e instanceof Absyn.SizeofExp) {
      Absyn.SizeofExp se = (Absyn.SizeofExp) e;
      Type t = (se.type != null) ? resolveTypeString(se.type, se.pos) : transExp(se.expression).ty;
      res = new ExpTy(translate.IntExp(sizeOf(t)), INT);
    } else if (e instanceof Absyn.CondExp) {
      Absyn.CondExp ce = (Absyn.CondExp) e;
      ExpTy cond = transExp(ce.condition), tExp = transExp(ce.thenExp), fExp = transExp(ce.elseExp);
      res = new ExpTy(translate.IfExp(cond.exp, tExp.exp, fExp.exp), tExp.ty);
    } else if (e instanceof Absyn.SeqExp) {
      Type ty = VOID;
      ExpList head = new ExpList(null, null), tail = head;
      for (Absyn.ExpList l = ((Absyn.SeqExp) e).list; l != null; l = l.tail) {
        ExpTy et = transExp(l.head);
        ty = et.ty;
        tail = tail.tail = new ExpList(et.exp, null);
      }
      res = new ExpTy(translate.SeqExp(head.tail), ty);
    } else res = new ExpTy(translate.Error(), INT);
    e.type = res.ty;
    return res;
  }

  private ExpTy transVar(Absyn.Var v) {
    if (v instanceof Absyn.SimpleVar) {
      Absyn.SimpleVar sv = (Absyn.SimpleVar) v;
      Entry x = (Entry) env.venv.get(sv.name);
      if (x instanceof VarEntry) {
        VarEntry ve = (VarEntry) x;
        if (ve.access == null) return new ExpTy(translate.IntExp(0), ve.ty);
        return new ExpTy(translate.SimpleVar(ve.access, level, sizeOf(ve.ty)), ve.ty);
      }
      if (x instanceof FunEntry) {
        FunEntry fe = (FunEntry) x;
        return new ExpTy(translate.IntExp(0), new Types.FUNCTION(fe.formals, fe.result));
      }
      error(sv.pos, "undeclared identifier: " + sv.name);
      return new ExpTy(translate.Error(), INT);
    }
    if (v instanceof Absyn.FieldVar) {
      Absyn.FieldVar fv = (Absyn.FieldVar) v;
      return lookupStructField(transVar(fv.var), fv.field, false, fv.pos);
    }
    if (v instanceof Absyn.SubscriptVar) {
      Absyn.SubscriptVar sv = (Absyn.SubscriptVar) v;
      ExpTy base = transVar(sv.var), idx = transExp(sv.index);
      Type elemTy = elementType(base.ty);
      return new ExpTy(translate.SubscriptVar(base.exp, idx.exp, sizeOf(elemTy)), elemTy);
    }
    return new ExpTy(translate.Error(), INT);
  }

  private ExpTy transMember(Absyn.MemberExp me) {
    return lookupStructField(transExp(me.target), me.member, me.throughPointer, me.pos);
  }

  private ExpTy lookupStructField(ExpTy base, Symbol fieldName, boolean isArrow, int pos) {
    Type t = base.ty.actual();
    if (isArrow) {
      if (t instanceof Types.POINTER) t = ((Types.POINTER) t).element.actual();
      else {
        error(pos, "pointer to struct required for '->'");
        return new ExpTy(translate.Error(), INT);
      }
    }
    if (t instanceof Types.RECORD) {
      int offset = 0;
      for (Types.RECORD f = (Types.RECORD) t; f != null; f = f.tail) {
        int fSize = sizeOf(f.fieldType);
        int align = Math.min(4, Math.max(1, fSize));
        offset = (offset + align - 1) & ~(align - 1);
        if (f.fieldName == fieldName) return new ExpTy(translate.FieldVar(base.exp, offset, fSize, isArrow), f.fieldType);
        offset += fSize;
      }
      error(pos, "no member named '" + fieldName + "'");
    } else error(pos, "struct or union required");
    return new ExpTy(translate.Error(), INT);
  }

  private ExpTy transUnary(Absyn.UnaryOpExp ue) {
    ExpTy inner = transExp(ue.exp);
    switch (ue.oper) {
      case Absyn.UnaryOpExp.ADDR_OF: return new ExpTy(translate.AddressOf(inner.exp), new Types.POINTER(inner.ty));
      case Absyn.UnaryOpExp.DEREF: {
        Type targetTy = elementType(inner.ty);
        return new ExpTy(translate.DerefVar(inner.exp, sizeOf(targetTy)), targetTy);
      }
      case Absyn.UnaryOpExp.NEG: return new ExpTy(translate.OpExp(Absyn.OpExp.MINUS, translate.IntExp(0), inner.exp), INT);
      case Absyn.UnaryOpExp.POS: return inner;
      case Absyn.UnaryOpExp.NOT: return new ExpTy(translate.OpExp(Absyn.OpExp.EQ, inner.exp, translate.IntExp(0)), INT);
      case Absyn.UnaryOpExp.PRE_INC:
      case Absyn.UnaryOpExp.POST_INC: {
        int step = isPointer(inner.ty) ? sizeOf(elementType(inner.ty)) : 1;
        return new ExpTy(translate.AssignExp(inner.exp, translate.OpExp(Absyn.OpExp.PLUS, inner.exp, translate.IntExp(step))), inner.ty);
      }
      case Absyn.UnaryOpExp.PRE_DEC:
      case Absyn.UnaryOpExp.POST_DEC: {
        int step = isPointer(inner.ty) ? sizeOf(elementType(inner.ty)) : 1;
        return new ExpTy(translate.AssignExp(inner.exp, translate.OpExp(Absyn.OpExp.MINUS, inner.exp, translate.IntExp(step))), inner.ty);
      }
      default: return inner;
    }
  }

  private ExpTy transAssign(Absyn.AssignExp ae) {
     ExpTy lhs = (ae.var != null) ? transVar(ae.var) : transExp(ae.target);
    ExpTy rhs = transExp(ae.exp);
    if (!compatible(lhs.ty, rhs.ty)) error(ae.pos, "incompatible assignment types");
    if (lhs.ty.actual() instanceof Types.RECORD) return new ExpTy(translate.StructAssignExp(lhs.exp, rhs.exp, sizeOf(lhs.ty)), lhs.ty);
    return new ExpTy(translate.AssignExp(lhs.exp, rhs.exp), lhs.ty);
  }

  private ExpTy transOp(Absyn.OpExp oe) {
    ExpTy left = transExp(oe.left), right = transExp(oe.right);
    if (oe.oper == Absyn.OpExp.PLUS || oe.oper == Absyn.OpExp.MINUS) {
      if (isPointer(left.ty) && isNumeric(right.ty)) return new ExpTy(translate.PtrArithExp(oe.oper, left.exp, right.exp, sizeOf(elementType(left.ty))), left.ty);
      if (oe.oper == Absyn.OpExp.MINUS && isPointer(left.ty) && isPointer(right.ty)) return new ExpTy(translate.PtrDiffExp(left.exp, right.exp, sizeOf(elementType(left.ty))), INT);
    }
    int op = (oe.oper > Absyn.OpExp.GE) ? Absyn.OpExp.PLUS : oe.oper;
    return new ExpTy(translate.OpExp(op, left.exp, right.exp), INT);
  }

  private ExpTy transCall(Absyn.CallExp ce) {
    ExpList argHead = new ExpList(null, null), argTail = argHead;
    for (Absyn.ExpList a = ce.args; a != null; a = a.tail) {
      argTail = argTail.tail = new ExpList(transExp(a.head).exp, null);
    }
    if (ce.func != null) {
      Entry x = (Entry) env.venv.get(ce.func);
      if (x instanceof FunEntry) {
        FunEntry fe = (FunEntry) x;
        boolean isVoid = fe.result.actual() instanceof Types.VOID;
        return new ExpTy(isVoid ? translate.ProcExp(fe.label, argHead.tail) : translate.FunExp(fe.label, argHead.tail), fe.result);
      }
      error(ce.pos, "undeclared function: " + ce.func);
      return new ExpTy(translate.Error(), INT);
    }
    ExpTy callee = transExp(ce.callee);
    Type ct = callee.ty.actual();
    if (ct instanceof Types.POINTER) ct = ((Types.POINTER) ct).element.actual();
    if (ct instanceof Types.FUNCTION) {
      Types.FUNCTION ft = (Types.FUNCTION) ct;
      return new ExpTy(translate.IndirectCallExp(callee.exp, argHead.tail, ft.result.actual() instanceof Types.VOID), ft.result);
    }
    error(ce.pos, "called object is not a function");
    return new ExpTy(translate.Error(), INT);
  }
}
