$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force -Path build | Out-Null
javac -d build src/CedarC.java
javac -cp build -d build src/CedarCServer.java
java -cp build CedarCServer @args
