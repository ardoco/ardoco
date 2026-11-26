// BitFields.h - named and anonymous bit-fields (declarator() is null in ANTLR)
#ifndef BITFIELDS_H
#define BITFIELDS_H

struct Flags {
    unsigned int count : 16;
    unsigned : 4;
    unsigned int ready : 1;
};

#endif // BITFIELDS_H