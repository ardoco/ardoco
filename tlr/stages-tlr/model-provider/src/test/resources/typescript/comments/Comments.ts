/**
 * Docs for standalone function.
 */
export function greet(name: string): string {
    return "hi " + name;
}

/**
 * Docs for Greeter interface.
 */
export interface Greeter {

    /**
     * Docs for interface method.
     */
    greet(name: string): string;
}

/**
 * Docs for Person class.
 */
export class Person {

    /**
     * Docs for class method.
     */
    sayHello(): string {
        return "hello";
    }
}

// Line comment for arrow helper
export const arrowHelper = (x: number): number => x + 1;