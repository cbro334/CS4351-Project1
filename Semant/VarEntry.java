package Semant;

public class VarEntry extends Entry {
  public Types.Type ty;
  public Translate.Access access;
  public VarEntry(Types.Type t, Translate.Access a) {
    ty = t;
    access = a;
  }
}
