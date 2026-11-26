// Forward declaration — must NOT become a class
class ForwardOnly;

// Elaborated type in a variable declaration — must NOT become a class
struct tm calendar;

// Typedef of incomplete struct — must NOT become a class
typedef struct Node Node;

// Real class definition — MUST become a class
class RealClass {
public:
    int value;
    void set(int v);
};

// Real struct definition — MUST become a class
struct RealStruct {
    int x;
};

void RealClass::set(int v) {
    value = v;
}

void demoLocals() {
    int topLevelLocal = 1;
    if (topLevelLocal > 0) {
        int insideIf = 2; // ANTLR visitFunctionBody does NOT collect this
    }
    for (int i = 0; i < 1; i++) {
        int insideFor = 3; // ANTLR visitFunctionBody does NOT collect this
    }
}

void takesElaborated(struct stat *s) {
    (void)s;
}

union ForwardUnion;
