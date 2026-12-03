Ejecutar modo dev
```
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Error en target
```
sudo rm -rf targ
./mvnw test
mvn clean compile
```

PSQL
```
docker exec -it devcontainer-postgres-1 psql -U gamevault_user -d gamevault_db -c "select * from estudio"
```