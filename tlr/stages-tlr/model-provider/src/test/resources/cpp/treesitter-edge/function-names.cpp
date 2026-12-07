#include <ostream>

namespace Names {

class Box {
public:
    Box();
    ~Box();
    char* pointerReturn();
    int& referenceReturn();
    int value() const;
    void overload(int x);
    void overload(double x);
};

Box::Box() {}
Box::~Box() {}

char* Box::pointerReturn() {
    return nullptr;
}

int& Box::referenceReturn() {
    static int v = 0;
    return v;
}

int Box::value() const {
    return 1;
}

void Box::overload(int x) {
    (void)x;
}

void Box::overload(double x) {
    (void)x;
}

std::ostream& operator<<(std::ostream& os, const Box& box) {
    (void)box;
    return os;
}

int main() {
    return 0;
}

} // namespace Names