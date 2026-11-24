# Запуск elqueuebeta (клініка cv, Чернівці) локально.
# MongoDB працює як служба Windows і стартує сама.

# Бекенд: Java 8 (на Java 17 не працює вхід — бракує JAXB), порт 8077
Start-Process -FilePath 'C:\Program Files\Java\jre1.8.0_503\bin\java.exe' `
  -ArgumentList '-jar','target\elqueuebeta-0.0.1-SNAPSHOT.jar' `
  -WorkingDirectory 'D:\elqueuebeta\elqueuebeta' `
  -RedirectStandardOutput 'D:\elqueuebeta\backend.log' `
  -RedirectStandardError 'D:\elqueuebeta\backend.err.log' -WindowStyle Hidden

# Фронтенд: Angular 5 потребує старого Node 10 (портативний, у D:\tools), порт 4200
$env:Path = "D:\tools\node-v10.24.1-win-x64;$env:Path"
Set-Location 'D:\elqueuebeta\elqueuebeta\front'
node node_modules\@angular\cli\bin\ng serve --locale uk
# Після повідомлення "Compiled successfully" відкрийте http://localhost:4200
