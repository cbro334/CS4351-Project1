package Translate;
import Temp.Temp;
import Temp.Label;

class IfThenElseExp extends Exp {
  Exp cond, a, b;
  Label t = new Label();
  Label f = new Label();
  Label join = new Label();

  IfThenElseExp(Exp cc, Exp aa, Exp bb) {
    cond = cc;
    a = aa;
    b = bb;
  }

  Tree.Stm unCx(Label tt, Label ff) {
          //ternary expression can appear inside conditions
          //if b == null (stm if), unCx isn't called
          if (b == null) {
                  return new Tree.SEQ(cond.unCx(t, ff), new Tree.SEQ(new Tree.LABEL(t), a.unCx(tt, ff)));
          }

          Tree.Stm aStm = a.unCx(tt, ff);
          if (aStm instanceof Tree.JUMP) {
                  Tree.JUMP aJump = (Tree.JUMP)aStm;
                  if (aJump.exp instanceof Tree.NAME) {
                          aStm = null;
                          t = ((Tree.NAME)aJump.exp).label;
                  }
          }

          Tree.Stm bStm = b.unCx(tt, ff);
          if (bStm instanceof Tree.JUMP) {
                  Tree.JUMP bJump = (Tree.JUMP)bStm;
                  if (bJump.exp instanceof Tree.NAME) {
                          bStm = null;
                          f = ((Tree.NAME)bJump.exp).label;
                  }
          }

          Tree.Stm condStm = cond.unCx(t, f);

          if (aStm == null && bStm == null){
                  return condStm;
          }
          if (aStm == null) {
                  return new Tree.SEQ(condStm, new Tree.SEQ(new Tree.LABEL(f), bStm));
          }
          if (bStm == null) {
                  return new Tree.SEQ(condStm, new Tree.SEQ(new Tree.LABEL(t), aStm));
          }
          return new Tree.SEQ(condStm, new Tree.SEQ(new Tree.SEQ(new Tree.LABEL(t), aStm), new Tree.SEQ(new Tree.LABEL(f), bStm)));
  }

  Tree.Exp unEx() {
        //if-without-else or void ternary expr can't yield value
        if (a == null || b == null){
                return null;
        }

        Tree.Exp aExp = a.unEx();
        Tree.Exp bExp = b.unEx();
        if (aExp == null || bExp == null) {
                return null;
        }

        Temp r = new Temp();
        return new Tree.ESEQ(
                        new Tree.SEQ(
                                new Tree.SEQ(cond.unCx(t, f), new Tree.SEQ(
                                                new Tree.SEQ(
                                                        new Tree.LABEL(t), new Tree.SEQ(
                                                                new Tree.MOVE(
                                                                        new Tree.TEMP(r), aExp), new Tree.JUMP(join))), new Tree.SEQ(
                                                        new Tree.LABEL(f), new Tree.SEQ(
                                                                new Tree.MOVE(
                                                                        new Tree.TEMP(r), bExp), new Tree.JUMP(join))))),
                                new Tree.LABEL(join)),
                        new Tree.TEMP(r));
  }

  Tree.Stm unNx() {
    Tree.Stm aStm = (a == null) ? null : a.unNx();
    if (aStm == null)
      t = join;
    else
      aStm = new Tree.SEQ(new Tree.SEQ(new Tree.LABEL(t), aStm),
                          new Tree.JUMP(join));

    Tree.Stm bStm = (b == null) ? null : b.unNx();
    if (bStm == null)
      f = join;
    else
      bStm = new Tree.SEQ(new Tree.SEQ(new Tree.LABEL(f), bStm),
                          new Tree.JUMP(join));

    if (aStm == null && bStm == null){
      return cond.unNx();
    }

    Tree.Stm condStm = cond.unCx(t, f);

    if (aStm == null)
      return new Tree.SEQ(new Tree.SEQ(condStm, bStm), new Tree.LABEL(join));

    if (bStm == null)
      return new Tree.SEQ(new Tree.SEQ(condStm, aStm), new Tree.LABEL(join));

    return new Tree.SEQ(new Tree.SEQ(condStm, new Tree.SEQ(aStm, bStm)),
                        new Tree.LABEL(join));
  }
}
