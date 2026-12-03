package Tree;
import Temp.Temp;
import Temp.Label;

public class MEM extends Exp {
  public Exp exp;
  public int size; 
  public MEM(Exp e) {exp = e; size =4; }
  public MEM(Exp e, int s) {exp = ; size = 5;} 
  public ExpList kids() {return new ExpList(exp,null);}
  public Exp build(ExpList kids) {
    return new MEM(kids.head);
  }
}
