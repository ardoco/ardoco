/* Forward declaration — must NOT become a class */
struct ForwardOnly;

/* Elaborated type in a variable declaration — must NOT become a class */
struct tm calendar;

/* Typedef of incomplete struct — must NOT become a class */
typedef struct Node Node;

/* Real struct definition — MUST become a class */
struct RealStruct {
    int x;
};

void takesElaborated(struct stat *s) {
    (void)s;
}

void demoLocals(void) {
    int topLevelLocal = 1;
    if (topLevelLocal > 0) {
        int insideIf = 2; /* ANTLR does not collect nested-block locals */
    }
    for (int i = 0; i < 1; i++) {
        int insideFor = 3; /* ANTLR does not collect nested-block locals */
    }
}
