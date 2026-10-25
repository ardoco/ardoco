import { Logger } from "./util/Logger";
import { Displayable } from "./ATsInterface";

/**
 * This is a Comment for ATsClass
 */
export class ATsClass implements Displayable {
    private name: string;

    constructor(name: string) {
        this.name = name;
    }

    // Displays the class name
    displayName(): void {
        Logger.info(this.name);
        console.log(this.name);
    }
}

export class BTsClass {
    value: number = 0;
}
