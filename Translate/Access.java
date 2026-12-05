
package Translate;

import Temp.Label;

public class Access {
  public Level home;
  public Frame.Access acc;
  public Label label;
  public boolean isArray;

  // Local variables and parameters
  public Access(Level h, Frame.Access a) {
    home = h;
    acc = a;
    label = null;
    isArray = false;
  }

  // Global variables
  public Access(Label lab, boolean array) {
    home = null;
    acc = null;
    label = lab;
    isArray = array;
  }
}
