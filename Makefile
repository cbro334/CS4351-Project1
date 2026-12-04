JFLAGS=-g
COURSE_CLASSES=/classes/cs4351/cs4351_bau/pub/classes
JAVA_CP=.:$(COURSE_CLASSES)
PARSER_SOURCES=$(wildcard Parse/*.java)
SEMANT_SOURCES=$(wildcard Semant/*.java)
TRANSLATE_SOURCES=$(wildcard Translate/*.java)

.PHONY: all clean

all: Parse/Main.class Translate/Main.class

Parse/Main.class: Parse/Grm.java Parse/sym.java Parse/Yylex.java $(PARSER_SOURCES) $(wildcard Absyn/*.java)
	javac $(JFLAGS) -cp "$(JAVA_CP)" Absyn/*.java $(PARSER_SOURCES)

Translate/Main.class: Parse/Main.class $(SEMANT_SOURCES) $(TRANSLATE_SOURCES)
	javac $(JFLAGS) -cp "$(JAVA_CP)" $(SEMANT_SOURCES) $(TRANSLATE_SOURCES)

Parse/Grm.java Parse/sym.java: Parse/Grm.cup
	cd Parse && java -cp "$(COURSE_CLASSES)" java_cup.Main -parser Grm -expect 1 -nonterms -compact_red < Grm.cup > Grm.out 2> Grm.err

Parse/Yylex.java: Parse/Tiger.lex
	cd Parse && java -cp "$(COURSE_CLASSES)" JLex.Main Tiger.lex && mv Tiger.lex.java Yylex.java

clean:
	rm -f Absyn/*.class Parse/*.class Semant/*.class Translate/*.class FindEscape/*.class Frame/*.class Mips/*.class Types/*.class Tree/*.class Temp/*.class Symbol/*.class Parse/Yylex.java Parse/Grm.java Parse/Grm.out Parse/Grm.err
