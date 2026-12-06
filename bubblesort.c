var int[5] numbers;
var int i;
var int j;
var int temp;

fun int main() {
    numbers[0] = 5;
    numbers[1] = 2;
    numbers[2] = 8;
    numbers[3] = 1;
    numbers[4] = 3;

    for (i = 0; i < 4; i = i + 1) {
        for (j = 0; j < 4 - i; j = j + 1) {
            if (numbers[j] > numbers[j + 1]) {
                temp = numbers[j];
                numbers[j] = numbers[j + 1];
                numbers[j + 1] = temp;
            }
        }
    }

    return 0;
}
