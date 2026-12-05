
# CSC 4351 Project 4: Intermediate Code + Instruction Selection

Team Members:
- Minseo Lee
- Courtney Platt
- Aaron Meche
- Christopher Brown



Project Overview

This project extends the original C89 lexical analyzer into a compiler front end and partial backend. It uses Java, JLex, and JavaCUP to parse source code, construct an Abstract Syntax Tree (AST), perform semantic analysis, and translate supported constructs into Tree Intermediate Representation (Tree IR).

The project uses Bubble Sort as a demonstration program written in the course's C dialect.


Implemention

Implemented:

Lexical analysis: Recognizes C89 language elements, including keywords, identifiers, operators, punctuators, integer literals, character literals, and string literals. Supports the additional var and fun keywords.

Parsing: Uses JavaCUP to parse source programs and construct an AST.

Semantic analysis: Performs semantic processing and type-related checks on supported constructs.

Global variables: Supports global scalar variables and arrays in translation.

Global storage allocation: Generates data fragments for global variables. Scalar variables receive storage, and arrays receive storage based on their dimensions and element size.

Tree IR translation: Translates supported expressions and statements into Tree IR, including assignments, arithmetic operations, comparisons, conditional jumps, loops, array accesses, and memory operations.



Testing

The project was built and tested on the LSU classes server.

The Bubble Sort test program was successfully parsed, processed through semantic analysis, and translated into Tree IR.

The generated Tree IR includes:

- Initialization of the array and global variables.

- Nested loops and loop conditions.

- Array indexing and memory accesses.

- Comparisons and conditional branches.

- Element swapping.

-The generated data fragments also allocate storage for the global variables and array.



Testing Commands

Build the project:
make
Run the semantic analysis test:

sh test_semantic.sh bubblesort.c

Generate and display Tree IR:

java -cp ".:/classes/cs4351/cs4351_bau/pub/classes:/classes/cs4351/cs4351_bau/pub/classes/chap4" Translate.Main bubblesort.c



Contributions

-Courtney Platt: helped developed and extended backend compiler architecture and tested the Bubble Sort program through Tree IR generation.

-Christopher Brown: assisted in Tree IR generation by adding methods in Translate.Translate and Translate.IfThenElseExp.

-Aaron Meche: Added testing cases and scripts, fixed package declarations, imports, and other syntax errors throughout the project.

-Minseo Lee: [Add contribution description.]




Limitations and Future Work

The project currently demonstrates successful parsing, semantic processing, global variable and array translation, and Tree IR generation for the Bubble Sort test program.

The backend is incomplete. In particular:

MIPS instruction selection is only partially implemented.

Complete translation from Tree IR to executable MIPS has not been verified.

Register allocation and the complete code-generation pipeline still need work.

Runtime execution of the generated Bubble Sort program has not been demonstrated.

Some compiler features and error-recovery behavior remain incomplete.


AI usage: 
Ai was used to help create testcases and debug


