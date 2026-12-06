package Temp; 

public class Temp {
	private static final java.util.ArrayList<Temp> temps = new java.util.ArrayList<>();
	public int num;

	public Temp() {
		num = temps.size();
		temps.add(this);
	}

	public int key() {
		return num;
	}

	public static Temp temp(int num) {
		return temps.get(num);
	}
    @Override
	public String toString() {
		return "T " + num;
	}
    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof Temp)) {
            return false;
        }
        return num == ((Temp) obj).num;
    }
    @Override
    public int hashCode() {
        return num;
    }
}
