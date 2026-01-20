find . -name "*.java" > sources.txt
javac -cp "lib/flatlaf-3.7.jar:lib/servlet-api.jar:lib/mysql-connector-j-9.5.0.jar" -d class @sources.txt
rm sources.txt 