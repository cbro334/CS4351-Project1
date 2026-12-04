package Translate;

import Symbol.Symbol;
import Util.BoolList;

public class Level {
  public Level parent;
  public Frame.Frame frame;
  public AccessList formals;

  public Level(Frame.Frame f) {
    frame = f;
  }

  public Level(Level parent, Symbol name, BoolList formals) {
    this(parent, name, formals, false);
  }

  public Level(Level parent, Symbol name, BoolList formals, boolean leaf) {
    this.parent = parent;
    this.frame = parent.frame.newFrame(name, formals);
    this.formals = allocFormals(this.frame.formals);
  }

  private AccessList allocFormals(Frame.AccessList f) {
    if (f == null) return null;
    return new AccessList(new Access(this, f.head), allocFormals(f.tail));
  }

  public Access allocLocal(boolean escape) {
    return new Access(this, frame.allocLocal(escape));
  }
}
