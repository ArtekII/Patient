#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"

# Définition des variables
APP_NAME="Patients"
SRC_DIR="src/main/java"
WEB_DIR="src/main/webapp"
RESC_DIR="src/main/resources"
BUILD_DIR="build"
LIB_DIR="lib"
TOMCAT_WEBAPPS="/home/itu/tomcat/tomcat/webapps"
SERVLET_API_JAR="$LIB_DIR/servlet-api.jar"
AUTUMN="$LIB_DIR/autumn.jar"

# Nettoyage et création du répertoire temporaire
rm -rf $BUILD_DIR
mkdir -p $BUILD_DIR/WEB-INF/classes

# Compilation des fichiers Java avec le JAR des Servlets
find $SRC_DIR -name "*.java" > sources.txt
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" --release 21 -parameters -cp "$LIB_DIR/*" -d "$BUILD_DIR/WEB-INF/classes" @sources.txt



# Copier les fichiers web (web.xml, JSP, etc.)
cp -r "$WEB_DIR/." "$BUILD_DIR/"
# Replace stale webapp libraries with the current runtime dependencies.
rm -rf "$BUILD_DIR/WEB-INF/lib"
mkdir -p "$BUILD_DIR/WEB-INF/lib"
for library in "$LIB_DIR"/*.jar; do
    [[ "$(basename "$library")" == "servlet-api.jar" ]] && continue
    cp "$library" "$BUILD_DIR/WEB-INF/lib/"
done

cp -r $RESC_DIR/* $BUILD_DIR/WEB-INF/classes/

# Keep credentials outside the WAR; record their local absolute file location.
if [[ -f "src/main/.env" ]]; then
    realpath "src/main/.env" > "$BUILD_DIR/WEB-INF/classes/database-config-path.txt"
fi


# Générer le fichier .war dans le dossier build
cd $BUILD_DIR || exit
"${JAVA_HOME:+$JAVA_HOME/bin/}jar" -cf $APP_NAME.war *
cd ..

# Build without deploying when requested.
if [[ "${1:-}" == "--build-only" ]]; then
    echo "Built $BUILD_DIR/$APP_NAME.war"
    exit 0
fi

# Déploiement dans Tomcat
cp -f $BUILD_DIR/$APP_NAME.war $TOMCAT_WEBAPPS/

echo ""

echo "Déploiement terminé. Redémarrez Tomcat si nécessaire."

echo ""