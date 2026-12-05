package Translate;
import Symbol.Symbol;
import Tree.BINOP;
import Tree.CJUMP;
import Temp.Temp;
import Temp.Label;

public class Translate {
  public Frame.Frame frame;
  public Translate(Frame.Frame f) {
    frame = f;
  }
  private Frag frags;
  public void procEntryExit(Level level, Exp body) {
    Frame.Frame myframe = level.frame;
    Tree.Exp bodyExp = (body == null) ? null : body.unEx();
    Tree.Stm bodyStm;
    if (bodyExp != null)
      bodyStm = MOVE(TEMP(myframe.RV()), bodyExp);
    else
      bodyStm = (body == null) ? null : body.unNx();
    ProcFrag frag = new ProcFrag(myframe.procEntryExit1(bodyStm), myframe);
    frag.next = frags;
    frags = frag;
  }
  public Frag getResult() {
    return frags;
  }

  public void globalVar(Label lab, int bytes) {
  DataFrag frag = new DataFrag(
      ".data\n.align 2\n" +
      lab.toString() + ":\n.space " + Math.max(1, bytes) + "\n"
  );

  frag.next = frags;
  frags = frag;
}

  private static Tree.Exp CONST(int value) {
    return new Tree.CONST(value);
  }
  private static Tree.Exp NAME(Label label) {
    return new Tree.NAME(label);
  }
  private static Tree.Exp TEMP(Temp temp) {
    return new Tree.TEMP(temp);
  }
  private static Tree.Exp BINOP(int binop, Tree.Exp left, Tree.Exp right) {
    return new Tree.BINOP(binop, left, right);
  }
  //l-values of different memory sizes
  private static Tree.Exp MEM(Tree.Exp exp, int size) {
    return new Tree.MEM(exp, size);
  }
  //default memory size for word/int
  private static Tree.Exp MEM(Tree.Exp exp) {
    return new Tree.MEM(exp, 4);
  }
  private static Tree.Exp CALL(Tree.Exp func, Tree.ExpList args) {
    return new Tree.CALL(func, args);
  }
  private static Tree.Exp ESEQ(Tree.Stm stm, Tree.Exp exp) {
    if (stm == null)
      return exp;
    return new Tree.ESEQ(stm, exp);
  }

  private static Tree.Stm MOVE(Tree.Exp dst, Tree.Exp src) {
    return new Tree.MOVE(dst, src);
  }
  private static Tree.Stm UEXP(Tree.Exp exp) {
    return new Tree.UEXP(exp);
  }
  private static Tree.Stm JUMP(Label target) {
    return new Tree.JUMP(target);
  }
  private static Tree.Stm CJUMP(int relop, Tree.Exp l, Tree.Exp r, Label t, Label f) {
    return new Tree.CJUMP(relop, l, r, t, f);
  }
  private static Tree.Stm SEQ(Tree.Stm left, Tree.Stm right) {
    if (left == null)
      return right;
    if (right == null)
      return left;
    return new Tree.SEQ(left, right);
  }
  private static Tree.Stm LABEL(Label label) {
    return new Tree.LABEL(label);
  }

  private static Tree.ExpList ExpList(Tree.Exp head, Tree.ExpList tail) {
    return new Tree.ExpList(head, tail);
  }
  private static Tree.ExpList ExpList(Tree.Exp head) {
    return ExpList(head, null);
  }
  private static Tree.ExpList ExpList(ExpList exp) {
    if (exp == null)
      return null;
    return ExpList(exp.head.unEx(), ExpList(exp.tail));
  }

  public Exp Error() {
    return new Ex(CONST(0));
  }

  //C L-values w/different memory sizes


public Exp SimpleVar(Access access, Level level, int size) {
  // Global variables use static data labels.
  if (access.home == null) {
    if (access.label != null) {
      // Arrays evaluate to their starting address.
      if (access.isArray)
        return new Ex(NAME(access.label));

      // Scalars evaluate to the value stored at their address.
      return new Ex(MEM(NAME(access.label), size));
    }

    throw new IllegalStateException("Global variable has no data label");
  }

  // Local variables use their stack frame.
  Tree.Exp fp = TEMP(level.frame.FP());
  return new Ex(access.acc.exp(fp, size));
}


  //Struct/Union member access: base_addr + byteOffset, Loaded w/fieldSize
  //isArrow t: ptr ->field, f:(&struct).field
  public Exp FieldVar(Exp base, int byteOffset, int fieldSize, boolean isArrow) {
    Tree.Exp addr = isArrow ? base.unEx() : AddressOf(base).unEx();
    if (byteOffset != 0) {
            addr = BINOP(BINOP.PLUS, addr, CONST(byteOffset));
    }
    return new Ex(MEM(addr, fieldSize));
  }

  //C array subscripting: *(base + index * elemSize)
  //no length header + no implicit bounds checks
  public Exp SubscriptVar(Exp base, Exp index, int elemSize) {
    Tree.Exp offset = (elemSize == 1)
            ? index.unEx()
            : BINOP(BINOP.MUL, index.unEx(), CONST(elemSize));
    Tree.Exp addr = BINOP(BINOP.PLUS, base.unEx(), offset);
    return new Ex(MEM(addr, elemSize));
  }

  //Pointer dereference: *ptr
  public Exp DerefVar(Exp ptr, int targetSize) {
          return new Ex(MEM(ptr.unEx(), targetSize));
  }

  //Address-of operator
  public Exp AddressOf(Exp lvalue) {
          Tree.Exp e = lvalue.unEx();
          if (e instanceof Tree.MEM) {
                  return new Ex(((Tree.MEM)e).exp);
          }
          throw new Error("Translate.AddressOf: expression is not an addressable l-value");
  }

  //Literals + Constants

  public Exp NilExp() {
    return new Ex(CONST(0));
  }

  public Exp IntExp(int value) {
    return new Ex(CONST(value));
  }

  private java.util.Hashtable strings = new java.util.Hashtable();
  public Exp StringExp(String lit) {
    String u = lit.intern();
    Label lab = (Label)strings.get(u);
    if (lab == null) {
      lab = new Label();
      strings.put(u, lab);
      DataFrag frag = new DataFrag(frame.string(lab, u));
      frag.next = frags;
      frags = frag;
    }
    return new Ex(NAME(lab));
  }

  //Function Calls (No static links)

  private Tree.Exp CallExp(Label fnLabel, ExpList args) {
    return CALL(NAME(fnLabel), ExpList(args));
  }
  //call throgh function pointer: (*fp)(args)
  public Exp IndirectCallExp(Exp fnPtr, ExpList args, boolean isVoid) {
          Tree.Exp call = CALL(fnPtr.unEx(), ExpList(args));
          return isVoid ? (Exp)new Nx(UEXP(call)) : (Exp)new Ex(call);
  }

  public Exp FunExp(Label fnLabel, ExpList args) {
          return new Ex(CallExp(fnLabel, args));
  }

  public Exp ProcExp(Label fnLabel, ExpList args) {
          return new Nx(UEXP(CallExp(fnLabel, args)));
  }

  //Operators + Pointer Arithmetic

  //Pointer + integer / Pointer
  public Exp PtrArithExp(int op, Exp ptr, Exp idx, int pointeeSize) {
          Tree.Exp scaled = (pointeeSize == 1)
                  ? idx.unEx()
                  : BINOP(BINOP.MUL, idx.unEx(), CONST(pointeeSize));
          int binop = (op == Absyn.OpExp.PLUS) ? BINOP.PLUS : BINOP.MINUS;
          return new Ex(BINOP(binop, ptr.unEx(), scaled));
  }

  //Pointer - Pointer -> (p1 - p2) / pointeeSize
  public Exp PtrDiffExp(Exp p1, Exp p2, int pointeeSize) {
          Tree.Exp diff = BINOP(BINOP.MINUS, p1.unEx(), p2.unEx());
          if (pointeeSize > 1) {
                  diff = BINOP(BINOP.DIV, diff, CONST(pointeeSize));
          }
          return new Ex(diff);
  }


  public Exp OpExp(int op, Exp left, Exp right) {
    switch(op) {
    case Absyn.OpExp.PLUS:
      return new Ex(BINOP(BINOP.PLUS,  left.unEx(), right.unEx()));
    case Absyn.OpExp.MINUS:
      return new Ex(BINOP(BINOP.MINUS, left.unEx(), right.unEx()));
    case Absyn.OpExp.MUL:
      return new Ex(BINOP(BINOP.MUL,   left.unEx(), right.unEx()));
    case Absyn.OpExp.DIV:
      return new Ex(BINOP(BINOP.DIV,   left.unEx(), right.unEx()));
    case Absyn.OpExp.LT:
      return new RelCx(CJUMP.LT, left.unEx(), right.unEx());
    case Absyn.OpExp.LE:
      return new RelCx(CJUMP.LE, left.unEx(), right.unEx());
    case Absyn.OpExp.GT:
      return new RelCx(CJUMP.GT, left.unEx(), right.unEx());
    case Absyn.OpExp.GE:
      return new RelCx(CJUMP.GE, left.unEx(), right.unEx());
    case Absyn.OpExp.EQ:
      return new RelCx(CJUMP.EQ, left.unEx(), right.unEx());
    case Absyn.OpExp.NE:
      return new RelCx(CJUMP.NE, left.unEx(), right.unEx());
    default:
      throw new Error("Translate.OpExp");
    }
  }

  //Stms + C Control Flow

  public Exp SeqExp(ExpList e) {
          if (e == null){
                  return new Nx(null);
          }
          Tree.Stm stm = null;
          for (; e.tail != null; e = e.tail){
                  stm = SEQ(stm, e.head.unNx());
          }
          Tree.Exp result = e.head.unEx();
          if (result == null) {
                  return new Nx(SEQ(stm, e.head.unNx()));
          }
          return new Ex(ESEQ(stm, result));
  }

  public Exp StrOpExp(int op, Exp left, Exp right) {
    Tree.Exp cmp = frame.externalCall("strcmp",
                                      ExpList(left.unEx(),
                                              ExpList(right.unEx())));
    switch(op) {
    case Absyn.OpExp.GT:
      return new RelCx(CJUMP.GT, cmp, CONST(0));
    case Absyn.OpExp.LT:
      return new RelCx(CJUMP.LT, cmp, CONST(0));
    case Absyn.OpExp.GE:
      return new RelCx(CJUMP.GE, cmp, CONST(0));
    case Absyn.OpExp.LE:
      return new RelCx(CJUMP.LE, cmp, CONST(0));
    case Absyn.OpExp.EQ:
      return new RelCx(CJUMP.EQ, cmp, CONST(0));
    case Absyn.OpExp.NE:
      return new RelCx(CJUMP.NE, cmp, CONST(0));
    default:
      throw new Error("Translate.StrOpExp");
    }
  }

  public Exp RecordExp(ExpList init) {
    int size = 0;
    for (ExpList exp = init; exp != null; exp = exp.tail)
      ++size;
    Temp r = new Temp();
    return new Ex
      (ESEQ(SEQ(MOVE(TEMP(r), frame.externalCall("allocRecord",
                                                 ExpList(CONST(size)))),
                initRecord(r, 0, init, frame.wordSize())),
            TEMP(r)));
  }
  private Tree.Stm initRecord(Temp r, int i, ExpList init, int wordSize) {
    if (init == null)
      return null;
    return
      SEQ(MOVE(MEM(BINOP(BINOP.PLUS, TEMP(r), CONST(i))), init.head.unEx()),
          initRecord(r, i + wordSize, init.tail, wordSize));
  }

  //C: assignment is an expression yielding the stored value
  public Exp AssignExp(Exp lhs, Exp rhs) {
    Tree.Exp dst = lhs.unEx();
    Tree.Exp src = rhs.unEx();
    //if dst is mem: compute address once so side effect trigger once
    if (dst instanceof Tree.MEM) {
            Tree.MEM mem = (Tree.MEM)dst;
            Temp addr = new Temp();
            Temp val = new Temp();
            Tree.Exp sizedDst = MEM(TEMP(addr), mem.size);
            return new Ex(ESEQ(SEQ(MOVE(TEMP(addr), mem.exp),
                                            SEQ(MOVE(TEMP(val), src),
                                                    MOVE(sizedDst, TEMP(val)))),
                                    sizedDst));
    }
    return new Ex(ESEQ(MOVE(dst, src), dst));
  }

  //Struct / Aggregate block copy
  public Exp StructAssignExp(Exp lhs, Exp rhs, int totalBytes) {
          Tree.Exp dstAddr = AddressOf(lhs).unEx();
          Tree.Exp srcAddr = AddressOf(rhs).unEx();
          Tree.Exp call = frame.externalCall("memcpy",
                          ExpList(dstAddr,
                                  ExpList(srcAddr,
                                          ExpList(CONST(totalBytes)))));
          return new Ex(ESEQ(UEXP(call), dstAddr));
  }

  public Exp IfExp(Exp cc, Exp aa, Exp bb) {
    return new IfThenElseExp(cc, aa, bb);
  }

  public Exp WhileExp(Exp test, Exp body, Label done) {
    Label c = new Label();
    Label b = new Label();
    return new Nx(SEQ(SEQ(SEQ(LABEL(c), test.unCx(b, done)),
                          SEQ(SEQ(LABEL(b), body.unNx()), JUMP(c))),
                      LABEL(done)));
  }

  //C: dowhile loop
  public Exp DoWhileExp(Exp body, Exp test, Label done) {
          Label b = new Label();
          return new Nx(SEQ(SEQ(LABEL(b), body.unNx()),
                                  SEQ(test.unCx(b, done), LABEL(done))));
  }

  //C: for loop
  public Exp ForExp(Exp init, Exp test, Exp step, Exp body, Label stepLabel, Label done) {
    Label condLabel = new Label();
    Label bodyLabel = new Label();
    Tree.Stm initStm = (init == null) ? null : init.unNx();
    Tree.Stm condStm = (test == null) ? JUMP(bodyLabel) : test.unCx(bodyLabel, done);
    Tree.Stm stepStm = (step == null) ? null : step.unNx();
    return new Nx
       (SEQ(initStm,
       SEQ(LABEL(condLabel),
               SEQ(condStm,
                       SEQ(LABEL(bodyLabel),
                               SEQ(body.unNx(),
                                       SEQ(LABEL(stepLabel),
                                               SEQ(stepStm,
                                                       SEQ(JUMP(condLabel), LABEL(done))))))))));
  }

  public Exp BreakExp(Label done) {
          return new Nx(JUMP(done));
  }

  public Exp ContinueExp(Label stepLabel) {
          return new Nx(JUMP(stepLabel));
  }

  public Exp ReturnExp(Exp val, Level level) {
          if (val == null) {
                  return new Nx(JUMP(level.frame.epilogueLabel()));
          }
          return new Nx(SEQ(MOVE(TEMP(level.frame.RV()), val.unEx()),JUMP(level.frame.epilogueLabel())));
  }

  public Exp LetExp(ExpList lets, Exp body) {
    Tree.Stm stm = null;
    for (ExpList e = lets; e != null; e = e.tail)
      stm = SEQ(stm, e.head.unNx());
    Tree.Exp result = body.unEx();
    if (result == null)
      return new Nx(SEQ(stm, body.unNx()));
    return new Ex(ESEQ(stm, result));
  }

  public Exp ArrayExp(Exp size, Exp init) {
    return new Ex
      (frame.externalCall("initArray",
                          ExpList(size.unEx(), ExpList(init.unEx()))));
  }

  public Exp VarDec(Access a, Exp init, int size) {
          if (init == null) {
                  return new Nx(null);
          }
    return new Nx(MOVE(a.acc.exp(TEMP(a.home.frame.FP())), init.unEx()));
  }

  public Exp TypeDec() {
    return new Nx(null);
  }

  public Exp FunctionDec() {
    return new Nx(null);
  }
}
