package Semant;

public class LoopVarEntry extends Entry {
  public Types.Type ty;
  public Frame.Access access;
  LoopVarEntry(Types.Type t, Frame.Access a) {
    ty = t;
    access = a;
  }
}
//Brandon
//package Semant;
//
//class LoopVarEntry extends VarEntry {
//  LoopVarEntry(Types.Type t) {
//    super(t);
//  }
//}
