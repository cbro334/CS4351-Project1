package Semant;
import Temp.Label;

public class FunEntry extends Entry {
	public Label label; 
	public Types.RECORD formals;
	public Types.Type result; 
	public boolean isDefined;
public FunEntry(Label l, Types.RECORD f, Types.Type r) {
	this(l, f, r, false);
}
public FunEntry(Label l, Types.RECORD f, Types.Type r, boolean defined){

	label =l;
	formals = f; 
	result = r;
	isDefined = defined;
 }
}
